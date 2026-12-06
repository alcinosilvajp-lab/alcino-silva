package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ArcadeRepository
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeSystem
import com.example.data.model.InstalledEmulatorApp
import com.example.data.model.LocalFolderRom
import com.example.data.model.MatchLog
import com.example.data.model.MatchResultType
import com.example.data.model.RemoteRomCatalogItem
import com.example.data.model.RomDownloadUiState
import com.example.data.model.RomEntry
import com.example.data.model.RomFolderConfig
import com.example.data.model.RomVerificationFailureReason
import com.example.data.model.RomVerificationResult
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.service.RomDownloadService
import com.example.data.service.RomVerificationService
import com.example.data.util.ConnectedGamepadInfo
import com.example.data.util.EmulatorLauncher
import com.example.data.util.GamepadDetector
import com.example.data.util.NetcodePingProbe
import com.example.data.util.NetcodePingReport
import com.example.data.util.RomChecksumUtil
import com.example.data.util.RomStorageRouter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ArcadeViewModel(
    private val repository: ArcadeRepository,
    private val currentUserId: String,
    private val defaultDisplayName: String,
    appContext: Context,
    private val googlePhotoUrl: String? = null,
    private val romVerificationService: RomVerificationService = RomVerificationService(repository),
    private val romDownloadService: RomDownloadService = RomDownloadService(romVerificationService)
) : ViewModel() {

    private val _pingState = MutableStateFlow<UiState<NetcodePingReport?>>(UiState.Success(null))
    val pingState: StateFlow<UiState<NetcodePingReport?>> = _pingState.asStateFlow()

    private val _isImportingRom = MutableStateFlow(false)
    val isImportingRom: StateFlow<Boolean> = _isImportingRom.asStateFlow()

    private val _romVerificationState = MutableStateFlow<UiState<RomVerificationResult?>>(UiState.Success(null))
    val romVerificationState: StateFlow<UiState<RomVerificationResult?>> = _romVerificationState.asStateFlow()

    private val _jsonCatalogState = MutableStateFlow<UiState<List<RemoteRomCatalogItem>>>(UiState.Success(emptyList()))
    val jsonCatalogState: StateFlow<UiState<List<RemoteRomCatalogItem>>> = _jsonCatalogState.asStateFlow()

    private val _romDownloadState = MutableStateFlow<RomDownloadUiState>(RomDownloadUiState.Idle)
    val romDownloadState: StateFlow<RomDownloadUiState> = _romDownloadState.asStateFlow()

    private val _folderRomsState = MutableStateFlow<UiState<List<LocalFolderRom>>>(UiState.Success(emptyList()))
    val folderRomsState: StateFlow<UiState<List<LocalFolderRom>>> = _folderRomsState.asStateFlow()

    private val _installedEmulators = MutableStateFlow<List<InstalledEmulatorApp>>(emptyList())
    val installedEmulators: StateFlow<List<InstalledEmulatorApp>> = _installedEmulators.asStateFlow()

    private val _selectedEmulatorPackage = MutableStateFlow<String?>(null)
    val selectedEmulatorPackage: StateFlow<String?> = _selectedEmulatorPackage.asStateFlow()

    private val _missingEmulatorRom = MutableStateFlow<Pair<String, String>?>(null)
    val missingEmulatorRom: StateFlow<Pair<String, String>?> = _missingEmulatorRom.asStateFlow()

    private val _activeTrainingGameTitle = MutableStateFlow<String?>(null)
    val activeTrainingGameTitle: StateFlow<String?> = _activeTrainingGameTitle.asStateFlow()

    private val _guestRomLibrary = MutableStateFlow<List<RomEntry>>(emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val romFolderConfig: StateFlow<RomFolderConfig> =
        RomStorageRouter.observeFolderConfig(appContext.applicationContext)
            .catch { emit(RomFolderConfig()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = RomFolderConfig()
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        if (currentUserId.isBlank()) {
            flowOf<UiState<UserProfile?>>(UiState.Success(null)).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(null)
            )
        } else {
            repository.observeUserProfile(currentUserId)
                .toUiStateFlow("observeUserProfile")
        }

    val romLibraryState: StateFlow<UiState<List<RomEntry>>> =
        if (currentUserId.isBlank()) {
            _guestRomLibrary
                .map<List<RomEntry>, UiState<List<RomEntry>>> { UiState.Success(it) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        } else {
            repository.observeRomLibrary(currentUserId)
                .toUiStateFlow("observeRomLibrary")
        }

    val allowedRomsState: StateFlow<UiState<List<AllowedRomEntry>>> =
        if (currentUserId.isBlank()) {
            flowOf<UiState<List<AllowedRomEntry>>>(UiState.Success(emptyList())).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        } else {
            repository.observeAllowedRoms()
                .toUiStateFlow("observeAllowedRoms")
        }

    val matchLogsState: StateFlow<UiState<List<MatchLog>>> =
        if (currentUserId.isBlank()) {
            flowOf<UiState<List<MatchLog>>>(UiState.Success(emptyList())).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )
        } else {
            repository.observeMatchLogs(currentUserId)
                .toUiStateFlow("observeMatchLogs")
        }

    val connectedGamepads: StateFlow<List<ConnectedGamepadInfo>> =
        GamepadDetector.observeGamepads(appContext.applicationContext)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    init {
        refreshFolderRoms(appContext.applicationContext)
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                repository.ensureUserProfile(defaultDisplayName, googlePhotoUrl)
                    .onFailure { Log.w(TAG, "Profile bootstrap failed", it) }
            }
        }
    }

    fun updateProfile(
        gamerTag: String,
        region: String,
        favoriteSystem: ArcadeSystem,
        bio: String,
        preferredDelay: Int
    ) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para salvar seu perfil na nuvem.")
            return
        }
        viewModelScope.launch {
            repository.updateUserProfile(gamerTag, region, favoriteSystem, bio, preferredDelay)
                .onSuccess { _events.tryEmit("Perfil atualizado na nuvem.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Erro ao atualizar perfil.") }
        }
    }

    fun importRomFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isImportingRom.value = true
            _romVerificationState.value = UiState.Loading
            if (currentUserId.isBlank()) {
                RomChecksumUtil.inspectUri(context.applicationContext, uri)
                    .onSuccess { computed ->
                        _romVerificationState.value = UiState.Success(null)
                        val entry = RomEntry(
                            id = "local_${System.currentTimeMillis()}",
                            userId = "local_guest",
                            title = computed.title,
                            fileName = computed.fileName,
                            system = computed.system.code,
                            crc32 = computed.crc32,
                            sha1 = computed.sha1,
                            sha256 = computed.sha256,
                            sizeBytes = computed.sizeBytes,
                            verified = false,
                            notes = "Hash calculado no modo local"
                        )
                        _guestRomLibrary.update { list -> listOf(entry) + list }
                        _events.tryEmit("SHA-256 local: ${computed.sha256.take(12)}... (Entre com Google para validar na lista oficial)")
                    }
                    .onFailure { error ->
                        val msg = error.localizedMessage ?: "Erro ao calcular assinatura da ROM."
                        _romVerificationState.value = UiState.Error(msg)
                        _events.tryEmit(msg)
                    }
                _isImportingRom.value = false
                return@launch
            }
            val verifyResult = romVerificationService.verifySelectedRom(context.applicationContext, uri)
            verifyResult.onSuccess { result ->
                _romVerificationState.value = UiState.Success(result)
                when (result) {
                    is RomVerificationResult.Verified -> {
                        repository.addRomEntry(
                            title = result.title,
                            fileName = result.fileName,
                            system = result.system,
                            crc32 = result.crc32,
                            sha1 = result.sha1,
                            sha256 = result.sha256,
                            sizeBytes = result.sizeBytes,
                            verified = true,
                            notes = "SHA-256 verificado na lista permitida"
                        ).onSuccess {
                            _events.tryEmit("Integridade confirmada: ${result.title} adicionada!")
                        }.onFailure { error ->
                            _events.tryEmit(error.localizedMessage ?: "Erro ao salvar ROM verificada.")
                        }
                    }
                    is RomVerificationResult.Rejected -> {
                        val reasonMsg = when (result.reason) {
                            RomVerificationFailureReason.NOT_IN_ALLOWLIST ->
                                "Integridade recusada: SHA-256 fora da lista permitida."
                            RomVerificationFailureReason.DISABLED_IN_ALLOWLIST ->
                                "ROM desativada na lista permitida."
                            RomVerificationFailureReason.SIZE_MISMATCH ->
                                "Integridade recusada: tamanho do arquivo diverge da lista permitida."
                        }
                        _events.tryEmit(reasonMsg)
                    }
                }
            }.onFailure { error ->
                _romVerificationState.value = UiState.Error(
                    error.localizedMessage ?: "Erro ao verificar integridade da ROM."
                )
                _events.tryEmit(error.localizedMessage ?: "Erro ao verificar arquivo ROM.")
            }
            _isImportingRom.value = false
        }
    }

    fun clearVerificationResult() {
        _romVerificationState.value = UiState.Success(null)
    }

    fun toggleRomFavorite(rom: RomEntry) {
        if (currentUserId.isBlank()) {
            _guestRomLibrary.update { list ->
                list.map { if (it.id == rom.id) it.copy(favorite = !it.favorite) else it }
            }
            return
        }
        viewModelScope.launch {
            repository.toggleRomFavorite(rom.id, !rom.favorite)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Erro ao favoritar ROM.") }
        }
    }

    fun deleteRomEntry(romId: String) {
        if (currentUserId.isBlank()) {
            _guestRomLibrary.update { list -> list.filterNot { it.id == romId } }
            _events.tryEmit("ROM removida da lista local.")
            return
        }
        viewModelScope.launch {
            repository.deleteRomEntry(romId)
                .onSuccess { _events.tryEmit("ROM removida da biblioteca.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Erro ao remover ROM.") }
        }
    }

    fun setRomFolderUri(context: Context, treeUri: Uri) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            RomStorageRouter.savePickedTreeUri(appCtx, treeUri)
                .onSuccess { config ->
                    _events.tryEmit("Pasta do emulador configurada: ${config.displayLabel}")
                    refreshFolderRoms(appCtx)
                }
                .onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Não foi possível salvar a pasta selecionada.")
                }
        }
    }

    fun clearRomFolderUri(context: Context) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            RomStorageRouter.clearPickedTreeUri(appCtx)
            _events.tryEmit("Usando pasta padrão do app (ArcadePulse/ROMs/<sistema>).")
            refreshFolderRoms(appCtx)
        }
    }

    fun refreshFolderRoms(context: Context) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _folderRomsState.value = UiState.Loading
            val emulators = EmulatorLauncher.detectInstalledEmulators(appCtx)
            _installedEmulators.value = emulators
            if (_selectedEmulatorPackage.value == null && emulators.isNotEmpty()) {
                _selectedEmulatorPackage.value = emulators.first().packageName
            }
            RomStorageRouter.scanFolderRoms(appCtx)
                .onSuccess { list ->
                    _folderRomsState.value = UiState.Success(list)
                }
                .onFailure { error ->
                    _folderRomsState.value = UiState.Error(
                        error.localizedMessage ?: "Não foi possível ler os jogos da pasta selecionada."
                    )
                }
        }
    }

    fun selectEmulatorPackage(packageName: String?) {
        _selectedEmulatorPackage.value = packageName
    }

    fun launchRomInEmulator(context: Context, documentUriString: String, fileName: String) {
        EmulatorLauncher.launchRom(
            context = context.applicationContext,
            documentUriString = documentUriString,
            fileName = fileName,
            preferredPackage = _selectedEmulatorPackage.value
        ).onSuccess { outcome ->
            if (outcome.needsFallbackDialog) {
                _missingEmulatorRom.value = documentUriString to fileName
            } else {
                _events.tryEmit(outcome.message)
            }
        }.onFailure { error ->
            _missingEmulatorRom.value = documentUriString to fileName
            _events.tryEmit(error.localizedMessage ?: "Não foi possível abrir o jogo diretamente.")
        }
    }

    fun dismissMissingEmulatorDialog() {
        _missingEmulatorRom.value = null
    }

    fun setActiveTrainingGameTitle(title: String?) {
        _activeTrainingGameTitle.value = title
    }

    fun forceOpenWithSystemChooser(context: Context, documentUriString: String, fileName: String) {
        _missingEmulatorRom.value = null
        EmulatorLauncher.forceSystemChooser(
            context = context.applicationContext,
            documentUriString = documentUriString,
            fileName = fileName
        ).onFailure {
            _events.tryEmit("Nenhum aplicativo no aparelho aceitou abrir $fileName.")
        }
    }

    fun openEmulatorStorePage(context: Context, packageName: String) {
        _missingEmulatorRom.value = null
        EmulatorLauncher.openPlayStoreForEmulator(context.applicationContext, packageName)
            .onFailure {
                _events.tryEmit("Não foi possível abrir a Play Store neste aparelho.")
            }
    }

    fun loadJsonCatalogFromUrl(context: Context, url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            _events.tryEmit("Cole uma URL HTTPS de manifesto JSON.")
            return
        }
        viewModelScope.launch {
            _jsonCatalogState.value = UiState.Loading
            RomStorageRouter.saveLastManifestUrl(context.applicationContext, trimmed)
            romDownloadService.fetchManifestFromUrl(trimmed)
                .onSuccess { items ->
                    _jsonCatalogState.value = UiState.Success(items)
                    _events.tryEmit("${items.size} ROMs carregadas do manifesto JSON.")
                }
                .onFailure { error ->
                    val message = error.localizedMessage ?: "Erro ao carregar JSON."
                    _jsonCatalogState.value = UiState.Error(message)
                    _events.tryEmit(message)
                }
        }
    }

    fun loadJsonCatalogFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _jsonCatalogState.value = UiState.Loading
            romDownloadService.fetchManifestFromUri(context.applicationContext, uri)
                .onSuccess { items ->
                    _jsonCatalogState.value = UiState.Success(items)
                    _events.tryEmit("${items.size} ROMs carregadas do arquivo JSON.")
                }
                .onFailure { error ->
                    val message = error.localizedMessage ?: "Erro ao ler arquivo JSON."
                    _jsonCatalogState.value = UiState.Error(message)
                    _events.tryEmit(message)
                }
        }
    }

    fun downloadCatalogRom(context: Context, item: RemoteRomCatalogItem) {
        if (_romDownloadState.value is RomDownloadUiState.Downloading) {
            _events.tryEmit("Aguarde o download atual concluir.")
            return
        }
        viewModelScope.launch {
            _romDownloadState.value = RomDownloadUiState.Downloading(
                itemId = item.id,
                title = item.title,
                fileName = item.fileName,
                progressFraction = null
            )
            romDownloadService.downloadAndRouteRom(
                context = context.applicationContext,
                item = item,
                verifyCloudAllowlist = currentUserId.isNotBlank(),
                onProgress = { progress ->
                    _romDownloadState.value = RomDownloadUiState.Downloading(
                        itemId = item.id,
                        title = item.title,
                        fileName = item.fileName,
                        progressFraction = progress
                    )
                }
            ).onSuccess { outcome ->
                _romDownloadState.value = RomDownloadUiState.Completed(outcome)
                _romVerificationState.value = UiState.Success(outcome.verificationResult)
                val isVerified = outcome.verificationResult is RomVerificationResult.Verified
                val destPath = outcome.routedFile.displayPath
                if (currentUserId.isBlank()) {
                    val localEntry = RomEntry(
                        id = "local_${System.currentTimeMillis()}",
                        userId = "local_guest",
                        title = item.title,
                        fileName = item.fileName,
                        system = item.system.code,
                        crc32 = outcome.computed.crc32,
                        sha1 = outcome.computed.sha1,
                        sha256 = outcome.computed.sha256,
                        sizeBytes = outcome.computed.sizeBytes,
                        verified = false,
                        notes = "Salva em $destPath"
                    )
                    _guestRomLibrary.update { list -> listOf(localEntry) + list }
                } else {
                    repository.addRomEntry(
                        title = item.title,
                        fileName = item.fileName,
                        system = item.system,
                        crc32 = outcome.computed.crc32,
                        sha1 = outcome.computed.sha1,
                        sha256 = outcome.computed.sha256,
                        sizeBytes = outcome.computed.sizeBytes,
                        verified = isVerified,
                        notes = "Salva em $destPath"
                    ).onFailure { error ->
                        Log.w(TAG, "Failed saving downloaded ROM metadata", error)
                    }
                }
                _events.tryEmit("ROM baixada e direcionada para: $destPath")
                refreshFolderRoms(context.applicationContext)
            }.onFailure { error ->
                val msg = error.localizedMessage ?: "Erro ao baixar ou direcionar ROM."
                _romDownloadState.value = RomDownloadUiState.Error(msg)
                _events.tryEmit(msg)
            }
        }
    }

    fun clearDownloadStatus() {
        _romDownloadState.value = RomDownloadUiState.Idle
    }

    fun recordMatchLog(
        opponentTag: String,
        gameTitle: String,
        system: ArcadeSystem,
        result: MatchResultType,
        avgPingMs: Int,
        rollbackFrames: Int,
        jitterMs: Int
    ) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para registrar partidas na nuvem.")
            return
        }
        val currentProfile = (userProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.recordMatchLog(
                opponentTag = opponentTag,
                gameTitle = gameTitle,
                system = system,
                result = result,
                avgPingMs = avgPingMs,
                rollbackFrames = rollbackFrames,
                jitterMs = jitterMs,
                currentProfile = currentProfile
            ).onSuccess {
                _events.tryEmit("Partida registrada e Elo atualizado!")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Erro ao registrar partida.")
            }
        }
    }

    fun runPingDiagnostics() {
        viewModelScope.launch {
            _pingState.value = UiState.Loading
            runCatching { NetcodePingProbe.runDiagnostics(roundsPerRelay = 2) }
                .onSuccess { report ->
                    _pingState.value = UiState.Success(report)
                }
                .onFailure { error ->
                    _pingState.value = UiState.Error(error.localizedMessage ?: "Falha no teste de rede.")
                }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tagSuffix: String): StateFlow<UiState<T>> {
        return map<T, UiState<T>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(tagSuffix, error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    private fun <T> unwrapError(source: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error in $source", rootError)
        return UiState.Error(rootError.localizedMessage ?: "Erro ao sincronizar dados.")
    }

    private companion object {
        const val TAG = "ArcadeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
