package com.example.data.firebase

import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.LobbyMessage
import com.example.data.model.LobbyStatus
import kotlinx.coroutines.flow.Flow

interface LobbyDataSource {
    fun observePublicLobbies(): Flow<List<ArcadeLobby>>
    fun observeLobbyMessages(lobbyId: String): Flow<List<LobbyMessage>>
    suspend fun createLobby(
        hostTag: String,
        gameTitle: String,
        system: ArcadeSystem,
        region: String,
        rollbackFrames: Int,
        maxPingMs: Int,
        notes: String
    ): Result<String>
    suspend fun joinLobbyAsChallenger(lobbyId: String, challengerTag: String): Result<Unit>
    suspend fun updateLobbyMatchState(
        lobbyId: String,
        newStatus: LobbyStatus,
        winnerTag: String? = null,
        clearChallenger: Boolean = false
    ): Result<Unit>
    suspend fun updateSpectatorCount(lobbyId: String, newCount: Long): Result<Unit>
    suspend fun deleteLobby(lobbyId: String): Result<Unit>
    suspend fun sendLobbyMessage(
        lobbyId: String,
        lobbyVisibility: String,
        senderTag: String,
        text: String,
        messageType: String = "chat"
    ): Result<Unit>
}
