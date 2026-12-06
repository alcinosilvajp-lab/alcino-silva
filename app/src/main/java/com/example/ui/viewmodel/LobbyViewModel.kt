package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LobbyDataSource
import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.LobbyMessage
import com.example.data.model.LobbyStatus
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LobbyViewModel(
    private val lobbyDataSource: LobbyDataSource,
    private val currentUserId: String,
    private val defaultDisplayName: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSystemFilter = MutableStateFlow<ArcadeSystem?>(null)
    val selectedSystemFilter: StateFlow<ArcadeSystem?> = _selectedSystemFilter.asStateFlow()

    private val _selectedLobbyId = MutableStateFlow<String?>(null)
    val selectedLobbyId: StateFlow<String?> = _selectedLobbyId.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val lobbiesState: StateFlow<UiState<List<ArcadeLobby>>> =
        if (currentUserId.isBlank()) {
            MutableStateFlow<UiState<List<ArcadeLobby>>>(
                UiState.Error("Usuário não autenticado.")
            ).asStateFlow()
        } else {
            lobbyDataSource.observePublicLobbies()
                .map<List<ArcadeLobby>, UiState<List<ArcadeLobby>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapError("observePublicLobbies", error)) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    val filteredLobbiesState: StateFlow<UiState<List<ArcadeLobby>>> =
        combine(lobbiesState, _searchQuery, _selectedSystemFilter) { state, query, system ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val trimmed = query.trim()
                    val filtered = state.data.filter { lobby ->
                        val matchesSystem = system == null || lobby.system == system.code
                        val matchesQuery = trimmed.isEmpty() ||
                            lobby.gameTitle.contains(trimmed, ignoreCase = true) ||
                            lobby.hostTag.contains(trimmed, ignoreCase = true) ||
                            lobby.region.contains(trimmed, ignoreCase = true)
                        matchesSystem && matchesQuery
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeLobbyState: StateFlow<ArcadeLobby?> =
        combine(lobbiesState, _selectedLobbyId) { state, lobbyId ->
            if (lobbyId.isNullOrBlank()) null
            else (state as? UiState.Success)?.data?.firstOrNull { it.id == lobbyId }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val activeLobbyMessagesState: StateFlow<UiState<List<LobbyMessage>>> =
        _selectedLobbyId
            .flatMapLatest { lobbyId ->
                if (currentUserId.isBlank() || lobbyId.isNullOrBlank()) {
                    flowOf<UiState<List<LobbyMessage>>>(UiState.Success(emptyList()))
                } else {
                    lobbyDataSource.observeLobbyMessages(lobbyId)
                        .map<List<LobbyMessage>, UiState<List<LobbyMessage>>> { UiState.Success(it) }
                        .catch { error -> emit(unwrapError("observeLobbyMessages", error)) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSystemFilter(system: ArcadeSystem?) {
        _selectedSystemFilter.value = system
    }

    fun selectLobby(lobbyId: String?) {
        _selectedLobbyId.value = lobbyId
    }

    fun createLobby(
        hostTag: String,
        gameTitle: String,
        system: ArcadeSystem,
        region: String,
        rollbackFrames: Int,
        maxPingMs: Int,
        notes: String,
        onCreated: (String) -> Unit = {}
    ) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para criar salas online.")
            return
        }
        val safeTitle = gameTitle.trim()
        if (safeTitle.length < 2) {
            _events.tryEmit("Informe um título de jogo com ao menos 2 caracteres.")
            return
        }
        if (_isSubmitting.value) return

        val resolvedTag = hostTag.ifBlank { defaultDisplayName }
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                lobbyDataSource.createLobby(
                    hostTag = resolvedTag,
                    gameTitle = safeTitle,
                    system = system,
                    region = region,
                    rollbackFrames = rollbackFrames,
                    maxPingMs = maxPingMs,
                    notes = notes
                ).onSuccess { newId ->
                    _selectedLobbyId.value = newId
                    _events.tryEmit("Sala criada! Aguardando desafiantes.")
                    onCreated(newId)
                }.onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Erro ao criar sala.")
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun joinLobby(
        lobby: ArcadeLobby,
        challengerTag: String,
        onJoined: () -> Unit = {}
    ) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para desafiar em salas online.")
            return
        }
        if (lobby.id.isBlank()) {
            _events.tryEmit("Sala inválida.")
            return
        }
        if (lobby.hostId == currentUserId) {
            _selectedLobbyId.value = lobby.id
            onJoined()
            return
        }
        val status = LobbyStatus.fromRaw(lobby.status)
        if (status != LobbyStatus.OPEN) {
            _events.tryEmit("Esta sala não está mais aberta para novos desafios.")
            return
        }
        if (_isSubmitting.value) return

        val resolvedTag = challengerTag.ifBlank { defaultDisplayName }
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                lobbyDataSource.joinLobbyAsChallenger(lobby.id, resolvedTag)
                    .onSuccess {
                        _selectedLobbyId.value = lobby.id
                        lobbyDataSource.sendLobbyMessage(
                            lobbyId = lobby.id,
                            lobbyVisibility = lobby.visibility,
                            senderTag = resolvedTag,
                            text = "$resolvedTag entrou na sala e lançou um desafio!",
                            messageType = "challenge"
                        )
                        _events.tryEmit("Você entrou na sala de ${lobby.hostTag}!")
                        onJoined()
                    }
                    .onFailure { error ->
                        _events.tryEmit(error.localizedMessage ?: "Não foi possível entrar na sala.")
                    }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateLobbyStatus(
        lobby: ArcadeLobby,
        actorTag: String,
        newStatus: LobbyStatus,
        winnerTag: String? = null,
        clearChallenger: Boolean = false
    ) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para atualizar a sala.")
            return
        }
        val resolvedTag = actorTag.ifBlank { defaultDisplayName }
        viewModelScope.launch {
            lobbyDataSource.updateLobbyMatchState(
                lobbyId = lobby.id,
                newStatus = newStatus,
                winnerTag = winnerTag,
                clearChallenger = clearChallenger
            ).onSuccess {
                val statusMsg = when (newStatus) {
                    LobbyStatus.IN_MATCH -> "Partida iniciada com atraso de ${lobby.rollbackFrames}q!"
                    LobbyStatus.FINISHED -> "Partida finalizada. Vencedor: ${winnerTag ?: "-"}"
                    LobbyStatus.CANCELLED -> "Sala encerrada."
                    LobbyStatus.OPEN -> "Desafio recusado. Sala aberta novamente."
                    LobbyStatus.CHALLENGED -> "Desafio ativo."
                }
                if (newStatus != LobbyStatus.FINISHED && newStatus != LobbyStatus.CANCELLED) {
                    lobbyDataSource.sendLobbyMessage(
                        lobbyId = lobby.id,
                        lobbyVisibility = lobby.visibility,
                        senderTag = resolvedTag,
                        text = statusMsg,
                        messageType = "system"
                    )
                }
                _events.tryEmit(statusMsg)
            }.onFailure { error ->
                _events.tryEmit(error.localizedMessage ?: "Erro ao atualizar sala.")
            }
        }
    }

    fun toggleSpectate(lobby: ArcadeLobby, entering: Boolean) {
        if (currentUserId.isBlank()) {
            _events.tryEmit("Modo teste local: entre com Google para assistir salas.")
            return
        }
        val nextCount = (lobby.spectatorCount + if (entering) 1L else -1L).coerceIn(0L, 500L)
        viewModelScope.launch {
            lobbyDataSource.updateSpectatorCount(lobby.id, nextCount)
                .onSuccess {
                    _events.tryEmit(if (entering) "Assistindo sala como espectador." else "Saiu do modo espectador.")
                }
                .onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Erro ao atualizar espectadores.")
                }
        }
    }

    fun deleteLobby(lobbyId: String, onDeleted: () -> Unit = {}) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            lobbyDataSource.deleteLobby(lobbyId)
                .onSuccess {
                    if (_selectedLobbyId.value == lobbyId) {
                        _selectedLobbyId.value = null
                    }
                    _events.tryEmit("Sala removida.")
                    onDeleted()
                }
                .onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Erro ao remover sala.")
                }
        }
    }

    fun sendChatMessage(lobby: ArcadeLobby, senderTag: String, text: String) {
        if (currentUserId.isBlank()) return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val resolvedTag = senderTag.ifBlank { defaultDisplayName }
        viewModelScope.launch {
            lobbyDataSource.sendLobbyMessage(
                lobbyId = lobby.id,
                lobbyVisibility = lobby.visibility,
                senderTag = resolvedTag,
                text = trimmed,
                messageType = "chat"
            ).onFailure { error ->
                _events.tryEmit(error.localizedMessage ?: "Falha ao enviar mensagem.")
            }
        }
    }

    private fun <T> unwrapError(source: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error in $source", rootError)
        return UiState.Error(rootError.localizedMessage ?: "Erro ao sincronizar salas.")
    }

    private companion object {
        const val TAG = "LobbyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
