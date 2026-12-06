package com.example.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ArcadeCommand
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.TouchStickType
import com.example.data.model.UiState
import com.example.data.util.ConnectedGamepadInfo
import com.example.ui.arena.AdaptiveAiControlPanel
import com.example.ui.arena.AdaptiveAiEngine
import com.example.ui.arena.ArenaCombatCanvas
import com.example.ui.arena.FighterState
import com.example.ui.arena.InputTapeEntry
import com.example.ui.components.ConfigurableTouchOverlay
import com.example.ui.components.ControllerMappingPanel
import com.example.ui.components.TouchControlCustomizerPanel
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta
import com.example.ui.viewmodel.ControlsLabViewModel
import com.example.ui.viewmodel.HardwareKeyOutcome
import kotlinx.coroutines.delay

@Composable
fun ArenaLabScreen(
    controlsViewModel: ControlsLabViewModel,
    connectedGamepads: List<ConnectedGamepadInfo>,
    modifier: Modifier = Modifier,
    activeTrainingGame: String? = null
) {
    val context = LocalContext.current

    val controlProfilesState by controlsViewModel.controlProfilesState.collectAsStateWithLifecycle()
    val buttonMappings by controlsViewModel.buttonMappings.collectAsStateWithLifecycle()
    val listeningCommand by controlsViewModel.listeningCommand.collectAsStateWithLifecycle()
    val lastCapturedKey by controlsViewModel.lastCapturedKey.collectAsStateWithLifecycle()
    val selectedSystem by controlsViewModel.selectedSystem.collectAsStateWithLifecycle()
    val layoutStyle by controlsViewModel.layoutStyle.collectAsStateWithLifecycle()
    val touchConfig by controlsViewModel.touchConfig.collectAsStateWithLifecycle()
    val isRepositionMode by controlsViewModel.isRepositionMode.collectAsStateWithLifecycle()
    val hapticsEnabled = touchConfig.hapticsEnabled
    val isFullscreenPlay by controlsViewModel.isFullscreenPlay.collectAsStateWithLifecycle()

    var simulatedDelayFrames by remember { mutableIntStateOf(2) }
    var profileName by remember { mutableStateOf("Meu Arcade NeoGeo") }
    var showAiPanel by remember { mutableStateOf(true) }
    var showConfigPanel by remember { mutableStateOf(false) }
    var showMappingPanel by remember { mutableStateOf(false) }

    var currentDir by remember { mutableIntStateOf(5) }
    var matchState by remember { mutableStateOf(AdaptiveAiEngine.createInitialState()) }
    var statusOverride by remember { mutableStateOf<String?>(null) }

    val inputTape = remember { mutableStateListOf<InputTapeEntry>() }
    val recentDirs = remember { mutableStateListOf<Int>() }

    fun triggerHaptic() {
        if (!hapticsEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(14L)
                }
            }
        }
    }

    fun pushInput(dir: Int, btnLabel: String) {
        if (dir != currentDir) {
            currentDir = dir
            recentDirs.add(dir)
            if (recentDirs.size > 10) recentDirs.removeAt(0)
            if (dir != 5) triggerHaptic()
        }
        val last = inputTape.firstOrNull()
        if (last != null && last.directionNumpad == dir && last.buttons == btnLabel) {
            inputTape[0] = last.copy(frames = (last.frames + 1).coerceAtMost(99))
        } else {
            inputTape.add(0, InputTapeEntry(dir, btnLabel, 1))
            if (inputTape.size > 8) inputTape.removeAt(inputTape.lastIndex)
        }
    }

    fun executeCommand(command: ArcadeCommand, buttonLabel: String) {
        triggerHaptic()
        statusOverride = null
        when (command) {
            ArcadeCommand.UP -> pushInput(8, "")
            ArcadeCommand.DOWN -> pushInput(2, "")
            ArcadeCommand.LEFT -> pushInput(4, "")
            ArcadeCommand.RIGHT -> pushInput(6, "")
            ArcadeCommand.COIN -> {
                pushInput(currentDir, "FICHA")
                matchState = matchState.copy(
                    player = matchState.player.copy(
                        powerGauge = (matchState.player.powerGauge + 100).coerceAtMost(FighterState.MAX_POWER)
                    ),
                    playerBanner = "FICHA INSERIDA • +1 BARRA MAX PARA SUPER!"
                )
            }
            ArcadeCommand.START -> {
                pushInput(currentDir, "INICIAR")
                matchState = matchState.copy(
                    player = FighterState(x = 0.25f, facingRight = true, powerGauge = matchState.player.powerGauge),
                    ai = FighterState(x = 0.75f, facingRight = false, powerGauge = matchState.ai.powerGauge),
                    projectiles = emptyList(),
                    roundResetTimer = 0,
                    playerBanner = "Posições restauradas • Memória da IA mantida!"
                )
            }
            else -> {
                pushInput(currentDir, buttonLabel)
                val seq = recentDirs.takeLast(4).joinToString("")
                val usedMotion = seq.contains("236") || seq.contains("26") ||
                    seq.contains("623") || seq.contains("421") ||
                    seq.contains("214") || seq.contains("24")
                matchState = AdaptiveAiEngine.applyPlayerInput(
                    state = matchState,
                    command = command,
                    currentDirectionNumpad = currentDir,
                    recentDirections = recentDirs.toList()
                )
                if (usedMotion) recentDirs.clear()
            }
        }
    }

    fun handleKeyEvent(composeEvent: androidx.compose.ui.input.key.KeyEvent): Boolean {
        val native = composeEvent.nativeKeyEvent
        val deviceName = InputDevice.getDevice(native.deviceId)?.name
        if (composeEvent.type == KeyEventType.KeyDown) {
            return when (val outcome = controlsViewModel.onHardwareKeyDown(native.keyCode, deviceName)) {
                is HardwareKeyOutcome.Captured -> {
                    statusOverride = "${outcome.command.shortLabel} mapeado para ${outcome.keyLabel}"
                    true
                }
                is HardwareKeyOutcome.Triggered -> {
                    executeCommand(outcome.command, outcome.command.shortLabel)
                    true
                }
                is HardwareKeyOutcome.Unmapped -> false
            }
        } else if (composeEvent.type == KeyEventType.KeyUp) {
            val mapped = controlsViewModel.resolveCommandForKeyCode(native.keyCode)
            if (mapped?.isDirectional == true) {
                pushInput(5, "")
                return true
            }
        }
        return false
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(16L)
            matchState = AdaptiveAiEngine.stepFrame(matchState, currentDir)
        }
    }

    val headerBanner = statusOverride ?: matchState.playerBanner

    if (isFullscreenPlay) {
        Dialog(
            onDismissRequest = { controlsViewModel.setFullscreenPlay(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler { controlsViewModel.setFullscreenPlay(false) }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF070D19))
                    .safeDrawingPadding()
                    .focusable()
                    .onPreviewKeyEvent(::handleKeyEvent)
                    .testTag("fullscreen_arena_overlay")
            ) {
                val isPortraitFullscreen = maxHeight > maxWidth
                val controlsBar: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xCC070D19),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = headerBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcadeAmber,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    matchState = AdaptiveAiEngine.toggleImpossibleLock(
                                        matchState,
                                        !matchState.habits.impossibleLock
                                    )
                                },
                                modifier = Modifier.testTag("fullscreen_impossible_button")
                            ) {
                                Text(if (matchState.habits.impossibleLock) "100% ON" else "100%")
                            }
                            OutlinedButton(
                                onClick = { controlsViewModel.setRepositionMode(!isRepositionMode) },
                                modifier = Modifier.testTag("fullscreen_reposition_button")
                            ) {
                                Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isRepositionMode) "Travado" else "Mover")
                            }
                            OutlinedButton(
                                onClick = { controlsViewModel.setFullscreenPlay(false) },
                                modifier = Modifier.testTag("exit_fullscreen_play_button")
                            ) {
                                Icon(Icons.Default.CloseFullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sair")
                            }
                        }
                    }
                }

                if (isPortraitFullscreen) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        controlsBar()
                        ArenaCombatCanvas(
                            matchState = matchState,
                            inputTape = inputTape,
                            simulatedDelayFrames = simulatedDelayFrames,
                            stageTitle = activeTrainingGame,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        ConfigurableTouchOverlay(
                            layoutStyle = layoutStyle,
                            touchConfig = touchConfig,
                            isRepositionMode = isRepositionMode,
                            baseStickSize = 158.dp,
                            onDirectionChanged = { dir -> pushInput(dir, "") },
                            onCommandPress = ::executeCommand,
                            onNudgeStickOffset = { dx, dy -> controlsViewModel.nudgeStickOffset(dx, dy) },
                            onNudgeButtonsOffset = { dx, dy -> controlsViewModel.nudgeButtonsOffset(dx, dy) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    ArenaCombatCanvas(
                        matchState = matchState,
                        inputTape = inputTape,
                        simulatedDelayFrames = simulatedDelayFrames,
                        floorFraction = 0.78f,
                        stageTitle = activeTrainingGame,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp)
                    ) {
                        controlsBar()
                    }
                    ConfigurableTouchOverlay(
                        layoutStyle = layoutStyle,
                        touchConfig = touchConfig,
                        isRepositionMode = isRepositionMode,
                        baseStickSize = 172.dp,
                        onDirectionChanged = { dir -> pushInput(dir, "") },
                        onCommandPress = ::executeCommand,
                        onNudgeStickOffset = { dx, dy -> controlsViewModel.nudgeStickOffset(dx, dy) },
                        onNudgeButtonsOffset = { dx, dy -> controlsViewModel.nudgeButtonsOffset(dx, dy) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 840.dp)
            .focusable()
            .onPreviewKeyEvent(::handleKeyEvent),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ARENA DE TREINO • IA ADAPTATIVA",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Text(
                    text = headerBanner,
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcadeAmber
                )
            }

            Button(
                onClick = { controlsViewModel.setFullscreenPlay(true) },
                modifier = Modifier.testTag("fullscreen_play_button")
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tela Cheia")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = showAiPanel,
                onClick = { showAiPanel = !showAiPanel },
                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("IA Adaptativa") },
                modifier = Modifier.testTag("toggle_ai_panel_chip")
            )
            FilterChip(
                selected = showConfigPanel,
                onClick = { showConfigPanel = !showConfigPanel },
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Personalizar Touch") },
                modifier = Modifier.testTag("toggle_pad_config_button")
            )
            FilterChip(
                selected = showMappingPanel,
                onClick = { showMappingPanel = !showMappingPanel },
                leadingIcon = { Icon(Icons.Default.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("Mapear Bluetooth/USB") },
                modifier = Modifier.testTag("toggle_mapping_panel_chip")
            )
        }

        // Physical controller detection badge
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(
                1.dp,
                if (connectedGamepads.isNotEmpty()) EmeraldPulse.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Gamepad,
                    contentDescription = null,
                    tint = if (connectedGamepads.isNotEmpty()) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (connectedGamepads.isEmpty()) {
                        "Nenhum controle Bluetooth/USB conectado • Controle touch multi-toque ativo"
                    } else {
                        "Controle ativo: ${connectedGamepads.joinToString { it.name }}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Interactive 60FPS Adaptive AI Training Stage Canvas
        ArenaCombatCanvas(
            matchState = matchState,
            inputTape = inputTape,
            simulatedDelayFrames = simulatedDelayFrames,
            stageTitle = activeTrainingGame,
            modifier = Modifier
                .fillMaxWidth()
                .height(245.dp)
                .clip(MaterialTheme.shapes.large)
                .border(
                    1.dp,
                    if (matchState.habits.impossibleLock) CrimsonAlert.copy(alpha = 0.8f)
                    else ElectricCyan.copy(alpha = 0.55f),
                    MaterialTheme.shapes.large
                )
        )

        // Multi-Touch Virtual Arcade Stick + Sanwa Buttons Pad
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                1.dp,
                if (isRepositionMode) NeonMagenta else MaterialTheme.colorScheme.outline
            ),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TouchStickType.entries.forEach { stickType ->
                        FilterChip(
                            selected = touchConfig.stickType == stickType,
                            onClick = { controlsViewModel.setTouchStickType(stickType) },
                            label = { Text(stickType.shortLabelPt) },
                            modifier = Modifier.testTag("quick_stick_chip_${stickType.code.lowercase()}")
                        )
                    }
                }

                ConfigurableTouchOverlay(
                    layoutStyle = layoutStyle,
                    touchConfig = touchConfig,
                    isRepositionMode = isRepositionMode,
                    baseStickSize = 152.dp,
                    onDirectionChanged = { dir -> pushInput(dir, "") },
                    onCommandPress = ::executeCommand,
                    onNudgeStickOffset = { dx, dy -> controlsViewModel.nudgeStickOffset(dx, dy) },
                    onNudgeButtonsOffset = { dx, dy -> controlsViewModel.nudgeButtonsOffset(dx, dy) }
                )
            }
        }

        if (showAiPanel) {
            AdaptiveAiControlPanel(
                matchState = matchState,
                onSelectMode = { mode ->
                    matchState = AdaptiveAiEngine.setTrainingMode(matchState, mode)
                },
                onToggleImpossibleLock = { locked ->
                    matchState = AdaptiveAiEngine.toggleImpossibleLock(matchState, locked)
                },
                onResetMemory = {
                    matchState = AdaptiveAiEngine.resetMemory(matchState)
                }
            )
        }

        if (showConfigPanel) {
            TouchControlCustomizerPanel(
                selectedSystem = selectedSystem,
                layoutStyle = layoutStyle,
                touchConfig = touchConfig,
                isRepositionMode = isRepositionMode,
                simulatedDelayFrames = simulatedDelayFrames,
                profileName = profileName,
                onProfileNameChange = { profileName = it },
                onSelectStickType = { controlsViewModel.setTouchStickType(it) },
                onSelectLayoutStyle = { controlsViewModel.setLayoutStyle(it) },
                onSelectArrangement = { controlsViewModel.setButtonArrangement(it) },
                onStickScaleChange = { controlsViewModel.setStickScale(it) },
                onButtonScaleChange = { controlsViewModel.setButtonScale(it) },
                onButtonSpacingChange = { controlsViewModel.setButtonSpacingDp(it) },
                onOpacityChange = { controlsViewModel.setStickOpacity(it) },
                onDeadzoneChange = { controlsViewModel.setDeadzone(it) },
                onSimulatedDelayChange = { simulatedDelayFrames = it },
                onDynamicStickChange = { controlsViewModel.setDynamicStickEnabled(it) },
                onHapticsChange = { controlsViewModel.setHapticsEnabled(it) },
                onShowUtilityButtonsChange = { controlsViewModel.setShowUtilityButtons(it) },
                onSwapSidesChange = { controlsViewModel.setSwapSides(it) },
                onRepositionModeChange = { controlsViewModel.setRepositionMode(it) },
                onResetPositions = { controlsViewModel.resetTouchPositions() },
                onResetTouchDefaults = { controlsViewModel.resetTouchConfigToDefault() },
                onSaveProfile = { controlsViewModel.saveCurrentProfile(profileName) }
            )
        }

        if (showMappingPanel) {
            ControllerMappingPanel(
                buttonMappings = buttonMappings,
                listeningCommand = listeningCommand,
                lastCapturedKey = lastCapturedKey,
                connectedGamepads = connectedGamepads,
                onStartListening = { controlsViewModel.startListeningForCommand(it) },
                onCancelListening = { controlsViewModel.cancelListening() },
                onAssignKeyCode = { cmd, code -> controlsViewModel.assignHardwareKey(cmd, code) },
                onResetDefaults = { controlsViewModel.resetMappingsToDefault() }
            )
        }

        val profiles = (controlProfilesState as? UiState.Success)?.data.orEmpty()
        if (profiles.isNotEmpty()) {
            Text(
                text = "PERFIS SALVOS NA NUVEM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            profiles.forEach { prof ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prof.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${ControlLayoutStyle.fromRaw(prof.layoutStyle).label} • Escala ${String.format("%.1fx", prof.buttonScale)} • ${prof.buttonMappings.size} teclas",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            OutlinedButton(
                                onClick = { controlsViewModel.applyControlProfile(prof) }
                            ) {
                                Text("Aplicar")
                            }
                            IconButton(onClick = { controlsViewModel.deleteProfile(prof.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remover perfil", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}
