package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ControlProfileDataSource
import com.example.data.model.ArcadeCommand
import com.example.data.model.ArcadeSystem
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.ControlProfile
import com.example.data.model.TouchButtonArrangement
import com.example.data.model.TouchControlConfig
import com.example.data.model.TouchStickType
import com.example.data.model.UiState
import com.example.data.util.TouchConfigStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CapturedHardwareKey(
    val keyCode: Int,
    val label: String,
    val deviceName: String? = null
)

sealed interface HardwareKeyOutcome {
    data class Captured(val command: ArcadeCommand, val keyCode: Int, val keyLabel: String) : HardwareKeyOutcome
    data class Triggered(val command: ArcadeCommand) : HardwareKeyOutcome
    data class Unmapped(val keyCode: Int) : HardwareKeyOutcome
}

class ControlsLabViewModel(
    private val profileDataSource: ControlProfileDataSource,
    private val currentUserId: String,
    appContext: Context? = null
) : ViewModel() {

    private val persistContext: Context? = appContext?.applicationContext

    private val _buttonMappings = MutableStateFlow(ArcadeCommand.defaultMappings())
    val buttonMappings: StateFlow<Map<ArcadeCommand, Int>> = _buttonMappings.asStateFlow()

    private val _listeningCommand = MutableStateFlow<ArcadeCommand?>(null)
    val listeningCommand: StateFlow<ArcadeCommand?> = _listeningCommand.asStateFlow()

    private val _lastCapturedKey = MutableStateFlow<CapturedHardwareKey?>(null)
    val lastCapturedKey: StateFlow<CapturedHardwareKey?> = _lastCapturedKey.asStateFlow()

    private val _selectedSystem = MutableStateFlow(ArcadeSystem.NEOGEO)
    val selectedSystem: StateFlow<ArcadeSystem> = _selectedSystem.asStateFlow()

    private val _layoutStyle = MutableStateFlow(ControlLayoutStyle.NEOGEO_4)
    val layoutStyle: StateFlow<ControlLayoutStyle> = _layoutStyle.asStateFlow()

    private val _touchConfig = MutableStateFlow(TouchControlConfig())
    val touchConfig: StateFlow<TouchControlConfig> = _touchConfig.asStateFlow()

    val buttonScale: StateFlow<Float> = _touchConfig
        .map { it.buttonScale }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _touchConfig.value.buttonScale)

    val stickOpacity: StateFlow<Float> = _touchConfig
        .map { it.stickOpacity }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _touchConfig.value.stickOpacity)

    val deadzone: StateFlow<Float> = _touchConfig
        .map { it.deadzone }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _touchConfig.value.deadzone)

    val hapticsEnabled: StateFlow<Boolean> = _touchConfig
        .map { it.hapticsEnabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _touchConfig.value.hapticsEnabled)

    val dynamicStickEnabled: StateFlow<Boolean> = _touchConfig
        .map { it.dynamicStick }
        .stateIn(viewModelScope, SharingStarted.Eagerly, _touchConfig.value.dynamicStick)

    private val _isRepositionMode = MutableStateFlow(false)
    val isRepositionMode: StateFlow<Boolean> = _isRepositionMode.asStateFlow()

    private val _isFullscreenPlay = MutableStateFlow(false)
    val isFullscreenPlay: StateFlow<Boolean> = _isFullscreenPlay.asStateFlow()

    private val _guestProfiles = MutableStateFlow<List<ControlProfile>>(emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        if (persistContext != null) {
            viewModelScope.launch {
                runCatching { TouchConfigStore.observe(persistContext).first() }
                    .onSuccess { persisted ->
                        _layoutStyle.value = persisted.layoutStyle
                        _touchConfig.value = persisted.touchConfig
                    }
            }
        }
    }

    val controlProfilesState: StateFlow<UiState<List<ControlProfile>>> =
        if (currentUserId.isBlank()) {
            _guestProfiles
                .map<List<ControlProfile>, UiState<List<ControlProfile>>> { UiState.Success(it) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        } else {
            profileDataSource.observeControlProfiles(currentUserId)
                .map<List<ControlProfile>, UiState<List<ControlProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing control profiles", firestoreError ?: error)
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Erro ao carregar perfis."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    fun startListeningForCommand(command: ArcadeCommand) {
        _listeningCommand.value = command
    }

    fun cancelListening() {
        _listeningCommand.value = null
    }

    fun assignHardwareKey(
        command: ArcadeCommand,
        keyCode: Int,
        deviceName: String? = null
    ) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN || keyCode == KeyEvent.KEYCODE_BACK) return
        _buttonMappings.update { current ->
            val updated = current.toMutableMap()
            val previousOwner = updated.entries.firstOrNull { it.key != command && it.value == keyCode }?.key
            val oldKeyForTarget = updated[command]
            updated[command] = keyCode
            if (previousOwner != null && oldKeyForTarget != null) {
                updated[previousOwner] = oldKeyForTarget
            }
            updated
        }
        val label = formatKeyCodeLabel(keyCode)
        _lastCapturedKey.value = CapturedHardwareKey(keyCode, label, deviceName)
        _listeningCommand.value = null
        _events.tryEmit("${command.shortLabel} mapeado para $label")
    }

    fun onHardwareKeyDown(keyCode: Int, deviceName: String? = null): HardwareKeyOutcome {
        val target = _listeningCommand.value
        if (target != null && keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_UNKNOWN) {
            assignHardwareKey(target, keyCode, deviceName)
            return HardwareKeyOutcome.Captured(target, keyCode, formatKeyCodeLabel(keyCode))
        }
        val mapped = resolveCommandForKeyCode(keyCode)
        return if (mapped != null) {
            _lastCapturedKey.value = CapturedHardwareKey(keyCode, formatKeyCodeLabel(keyCode), deviceName)
            HardwareKeyOutcome.Triggered(mapped)
        } else {
            HardwareKeyOutcome.Unmapped(keyCode)
        }
    }

    fun resolveCommandForKeyCode(keyCode: Int): ArcadeCommand? {
        return _buttonMappings.value.entries.firstOrNull { it.value == keyCode }?.key
    }

    fun resetMappingsToDefault() {
        _buttonMappings.value = ArcadeCommand.defaultMappings()
        _listeningCommand.value = null
        _events.tryEmit("Mapeamento restaurado para o padrão Arcade.")
    }

    fun setSelectedSystem(system: ArcadeSystem) {
        _selectedSystem.value = system
    }

    fun setLayoutStyle(style: ControlLayoutStyle) {
        _layoutStyle.value = style
        persistTouchConfig()
    }

    fun setTouchStickType(stickType: TouchStickType) {
        updateTouchConfig { current ->
            current.copy(
                stickType = stickType,
                dynamicStick = if (stickType == TouchStickType.FLOATING_ANALOG) true else current.dynamicStick
            )
        }
        _events.tryEmit("Manche alterado para: ${stickType.labelPt}")
    }

    fun setButtonArrangement(arrangement: TouchButtonArrangement) {
        updateTouchConfig { it.copy(buttonArrangement = arrangement) }
    }

    fun setStickScale(scale: Float) {
        updateTouchConfig { it.copy(stickScale = scale.coerceIn(0.75f, 1.40f)) }
    }

    fun setButtonScale(scale: Float) {
        updateTouchConfig { it.copy(buttonScale = scale.coerceIn(0.75f, 1.40f)) }
    }

    fun setButtonSpacingDp(spacingDp: Float) {
        updateTouchConfig { it.copy(buttonSpacingDp = spacingDp.coerceIn(4f, 20f)) }
    }

    fun setStickOpacity(opacity: Float) {
        updateTouchConfig { it.copy(stickOpacity = opacity.coerceIn(0.25f, 1.0f)) }
    }

    fun setDeadzone(value: Float) {
        updateTouchConfig { it.copy(deadzone = value.coerceIn(0.05f, 0.40f)) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        updateTouchConfig { it.copy(hapticsEnabled = enabled) }
    }

    fun setDynamicStickEnabled(enabled: Boolean) {
        updateTouchConfig { it.copy(dynamicStick = enabled) }
    }

    fun setShowUtilityButtons(enabled: Boolean) {
        updateTouchConfig { it.copy(showUtilityButtons = enabled) }
    }

    fun setSwapSides(enabled: Boolean) {
        updateTouchConfig { it.copy(swapSides = enabled) }
    }

    fun nudgeStickOffset(deltaX: Float, deltaY: Float) {
        updateTouchConfig {
            it.copy(
                stickOffsetX = (it.stickOffsetX + deltaX).coerceIn(-160f, 160f),
                stickOffsetY = (it.stickOffsetY + deltaY).coerceIn(-160f, 160f)
            )
        }
    }

    fun nudgeButtonsOffset(deltaX: Float, deltaY: Float) {
        updateTouchConfig {
            it.copy(
                buttonsOffsetX = (it.buttonsOffsetX + deltaX).coerceIn(-160f, 160f),
                buttonsOffsetY = (it.buttonsOffsetY + deltaY).coerceIn(-160f, 160f)
            )
        }
    }

    fun setRepositionMode(enabled: Boolean) {
        _isRepositionMode.value = enabled
    }

    fun resetTouchPositions() {
        updateTouchConfig {
            it.copy(
                stickOffsetX = 0f,
                stickOffsetY = 0f,
                buttonsOffsetX = 0f,
                buttonsOffsetY = 0f
            )
        }
        _events.tryEmit("Posições do manche e botões centralizadas.")
    }

    fun resetTouchConfigToDefault() {
        _layoutStyle.value = ControlLayoutStyle.NEOGEO_4
        _touchConfig.value = TouchControlConfig()
        _isRepositionMode.value = false
        persistTouchConfig()
        _events.tryEmit("Controle touch restaurado para o padrão.")
    }

    fun setFullscreenPlay(enabled: Boolean) {
        _isFullscreenPlay.value = enabled
        if (!enabled) _isRepositionMode.value = false
    }

    fun applyControlProfile(profile: ControlProfile) {
        _selectedSystem.value = ArcadeSystem.fromRaw(profile.system)
        _layoutStyle.value = ControlLayoutStyle.fromRaw(profile.layoutStyle)
        updateTouchConfig { current ->
            current.copy(
                buttonScale = profile.buttonScale.toFloat().coerceIn(0.75f, 1.40f),
                stickOpacity = profile.stickOpacity.toFloat().coerceIn(0.25f, 1.0f),
                deadzone = profile.deadzone.toFloat().coerceIn(0.05f, 0.40f),
                hapticsEnabled = profile.hapticsEnabled
            )
        }
        val mergedMappings = ArcadeCommand.defaultMappings().toMutableMap()
        profile.buttonMappings.forEach { (code, keyLong) ->
            val cmd = ArcadeCommand.fromCode(code)
            val keyInt = keyLong.toInt()
            if (cmd != null && keyInt > 0) {
                mergedMappings[cmd] = keyInt
            }
        }
        _buttonMappings.value = mergedMappings
        _listeningCommand.value = null
        _events.tryEmit("Perfil \"${profile.name}\" aplicado!")
    }

    fun saveCurrentProfile(name: String) {
        val cleanName = name.trim().ifBlank { "Perfil Arcade" }
        val serializedMappings = _buttonMappings.value.entries.associate { (cmd, code) ->
            cmd.code to code
        }
        val cfg = _touchConfig.value
        if (currentUserId.isBlank()) {
            val localProfile = ControlProfile(
                id = "local_${System.currentTimeMillis()}",
                userId = "local_guest",
                name = cleanName,
                system = _selectedSystem.value.code,
                layoutStyle = _layoutStyle.value.code,
                buttonScale = cfg.buttonScale.toDouble().coerceIn(0.6, 1.6),
                stickOpacity = cfg.stickOpacity.toDouble().coerceIn(0.2, 1.0),
                deadzone = cfg.deadzone.toDouble().coerceIn(0.05, 0.45),
                hapticsEnabled = cfg.hapticsEnabled,
                active = true,
                buttonMappings = serializedMappings.mapValues { it.value.toLong() }
            )
            _guestProfiles.update { list ->
                listOf(localProfile) + list.filterNot { it.name.equals(cleanName, ignoreCase = true) }
            }
            _events.tryEmit("Perfil \"$cleanName\" salvo localmente para teste!")
            return
        }
        viewModelScope.launch {
            profileDataSource.saveControlProfile(
                name = cleanName,
                system = _selectedSystem.value,
                layoutStyle = _layoutStyle.value,
                buttonScale = cfg.buttonScale.toDouble().coerceIn(0.6, 1.6),
                stickOpacity = cfg.stickOpacity.toDouble().coerceIn(0.2, 1.0),
                deadzone = cfg.deadzone.toDouble().coerceIn(0.05, 0.45),
                hapticsEnabled = cfg.hapticsEnabled,
                buttonMappings = serializedMappings
            ).onSuccess {
                _events.tryEmit("Perfil \"$cleanName\" e mapeamento salvos na nuvem!")
            }.onFailure { error ->
                _events.tryEmit(error.localizedMessage ?: "Erro ao salvar perfil de controle.")
            }
        }
    }

    fun deleteProfile(profileId: String) {
        if (currentUserId.isBlank()) {
            _guestProfiles.update { list -> list.filterNot { it.id == profileId } }
            _events.tryEmit("Perfil local removido.")
            return
        }
        viewModelScope.launch {
            profileDataSource.deleteControlProfile(profileId)
                .onSuccess { _events.tryEmit("Perfil removido.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Erro ao remover perfil.") }
        }
    }

    private fun updateTouchConfig(transform: (TouchControlConfig) -> TouchControlConfig) {
        _touchConfig.update(transform)
        persistTouchConfig()
    }

    private fun persistTouchConfig() {
        val ctx = persistContext ?: return
        val style = _layoutStyle.value
        val cfg = _touchConfig.value
        viewModelScope.launch {
            runCatching { TouchConfigStore.save(ctx, style, cfg) }
        }
    }

    companion object {
        private const val TAG = "ControlsLabVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        val quickPresetKeys: List<Pair<Int, String>> = listOf(
            KeyEvent.KEYCODE_BUTTON_A to "Botão A",
            KeyEvent.KEYCODE_BUTTON_B to "Botão B",
            KeyEvent.KEYCODE_BUTTON_X to "Botão X",
            KeyEvent.KEYCODE_BUTTON_Y to "Botão Y",
            KeyEvent.KEYCODE_BUTTON_L1 to "L1 / LB",
            KeyEvent.KEYCODE_BUTTON_R1 to "R1 / RB",
            KeyEvent.KEYCODE_BUTTON_L2 to "L2 / LT",
            KeyEvent.KEYCODE_BUTTON_R2 to "R2 / RT",
            KeyEvent.KEYCODE_BUTTON_THUMBL to "L3",
            KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
            KeyEvent.KEYCODE_BUTTON_SELECT to "Selecionar",
            KeyEvent.KEYCODE_BUTTON_START to "Iniciar"
        )

        fun formatKeyCodeLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> "Direcional ↑"
            KeyEvent.KEYCODE_DPAD_DOWN -> "Direcional ↓"
            KeyEvent.KEYCODE_DPAD_LEFT -> "Direcional ←"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "Direcional →"
            KeyEvent.KEYCODE_BUTTON_A -> "Botão A / ✕"
            KeyEvent.KEYCODE_BUTTON_B -> "Botão B / ○"
            KeyEvent.KEYCODE_BUTTON_X -> "Botão X / □"
            KeyEvent.KEYCODE_BUTTON_Y -> "Botão Y / △"
            KeyEvent.KEYCODE_BUTTON_L1 -> "L1 / LB"
            KeyEvent.KEYCODE_BUTTON_R1 -> "R1 / RB"
            KeyEvent.KEYCODE_BUTTON_L2 -> "L2 / LT"
            KeyEvent.KEYCODE_BUTTON_R2 -> "R2 / RT"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "Selecionar"
            KeyEvent.KEYCODE_BUTTON_START -> "Iniciar"
            KeyEvent.KEYCODE_BUTTON_1 -> "Botão 1"
            KeyEvent.KEYCODE_BUTTON_2 -> "Botão 2"
            KeyEvent.KEYCODE_BUTTON_3 -> "Botão 3"
            KeyEvent.KEYCODE_BUTTON_4 -> "Botão 4"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        }
    }
}
