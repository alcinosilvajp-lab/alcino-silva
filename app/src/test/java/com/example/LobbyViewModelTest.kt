package com.example

import com.example.data.firebase.LobbyDataSource
import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.LobbyMessage
import com.example.data.model.LobbyStatus
import com.example.data.model.UiState
import com.example.ui.viewmodel.LobbyViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LobbyViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `listagem e filtragem por sistema funcionam corretamente`() = runTest {
        val fakeDataSource = FakeLobbyDataSource()
        val viewModel = LobbyViewModel(fakeDataSource, "user_bob", "Bob98")
        val collectorJob = backgroundScope.launch { viewModel.filteredLobbiesState.collect {} }

        advanceUntilIdle()
        val initial = viewModel.filteredLobbiesState.value
        assertTrue(initial is UiState.Success)
        assertEquals(2, (initial as UiState.Success).data.size)

        viewModel.setSystemFilter(ArcadeSystem.CPS3)
        advanceUntilIdle()
        val filtered = viewModel.filteredLobbiesState.value as UiState.Success
        assertEquals(1, filtered.data.size)
        assertEquals("Street Fighter III: 3rd Strike", filtered.data.first().gameTitle)

        collectorJob.cancel()
    }

    @Test
    fun `createLobby adiciona sala no Firestore e seleciona a sala criada`() = runTest {
        val fakeDataSource = FakeLobbyDataSource()
        val viewModel = LobbyViewModel(fakeDataSource, "user_alice", "KyoMain")
        val collectorJob = backgroundScope.launch { viewModel.lobbiesState.collect {} }

        var createdId: String? = null
        viewModel.createLobby(
            hostTag = "KyoMain",
            gameTitle = "Garou: Mark of the Wolves",
            system = ArcadeSystem.NEOGEO,
            region = "SA-East",
            rollbackFrames = 2,
            maxPingMs = 100,
            notes = "FT5"
        ) { id ->
            createdId = id
        }

        advanceUntilIdle()
        assertEquals("lobby_new_1", createdId)
        assertEquals("lobby_new_1", viewModel.selectedLobbyId.value)
        val lobbies = (viewModel.lobbiesState.value as UiState.Success).data
        assertTrue(lobbies.any { it.gameTitle == "Garou: Mark of the Wolves" })

        collectorJob.cancel()
    }

    @Test
    fun `joinLobby entra na sala aberta e atualiza status para challenged`() = runTest {
        val fakeDataSource = FakeLobbyDataSource()
        val viewModel = LobbyViewModel(fakeDataSource, "user_bob", "TerryBR")
        val collectorJob = backgroundScope.launch { viewModel.lobbiesState.collect {} }
        advanceUntilIdle()

        val targetLobby = (viewModel.lobbiesState.value as UiState.Success).data
            .first { it.id == "lobby_kof" }

        var joinedCalled = false
        viewModel.joinLobby(targetLobby, "TerryBR") {
            joinedCalled = true
        }
        advanceUntilIdle()

        assertTrue(joinedCalled)
        assertEquals("lobby_kof", viewModel.selectedLobbyId.value)
        val updated = (viewModel.lobbiesState.value as UiState.Success).data
            .first { it.id == "lobby_kof" }
        assertEquals(LobbyStatus.CHALLENGED.code, updated.status)
        assertEquals("TerryBR", updated.challengerTag)
        assertTrue(fakeDataSource.sentMessages.isNotEmpty())

        collectorJob.cancel()
    }

    @Test
    fun `unauthenticated userId emite erro sem abrir listener`() = runTest {
        val fakeDataSource = FakeLobbyDataSource()
        val viewModel = LobbyViewModel(fakeDataSource, "", "Guest")
        val state = viewModel.lobbiesState.first()
        assertTrue(state is UiState.Error)
    }

    private class FakeLobbyDataSource : LobbyDataSource {
        private val lobbiesFlow = MutableStateFlow(
            listOf(
                ArcadeLobby(
                    id = "lobby_kof",
                    hostId = "user_alice",
                    hostTag = "KyoMain",
                    gameTitle = "The King of Fighters '98",
                    system = ArcadeSystem.NEOGEO.code,
                    region = "SA-East",
                    visibility = "public",
                    status = LobbyStatus.OPEN.code,
                    rollbackFrames = 2L,
                    maxPingMs = 120L
                ),
                ArcadeLobby(
                    id = "lobby_sf3",
                    hostId = "user_ryu",
                    hostTag = "MakotoBR",
                    gameTitle = "Street Fighter III: 3rd Strike",
                    system = ArcadeSystem.CPS3.code,
                    region = "SA-East",
                    visibility = "public",
                    status = LobbyStatus.OPEN.code,
                    rollbackFrames = 2L,
                    maxPingMs = 100L
                )
            )
        )
        private val messagesFlow = MutableStateFlow<List<LobbyMessage>>(emptyList())
        val sentMessages = mutableListOf<LobbyMessage>()

        override fun observePublicLobbies(): Flow<List<ArcadeLobby>> = lobbiesFlow

        override fun observeLobbyMessages(lobbyId: String): Flow<List<LobbyMessage>> =
            messagesFlow.map { list -> list.filter { it.lobbyId == lobbyId } }

        override suspend fun createLobby(
            hostTag: String,
            gameTitle: String,
            system: ArcadeSystem,
            region: String,
            rollbackFrames: Int,
            maxPingMs: Int,
            notes: String
        ): Result<String> {
            val newLobby = ArcadeLobby(
                id = "lobby_new_1",
                hostId = "user_alice",
                hostTag = hostTag,
                gameTitle = gameTitle,
                system = system.code,
                region = region,
                visibility = "public",
                status = LobbyStatus.OPEN.code,
                rollbackFrames = rollbackFrames.toLong(),
                maxPingMs = maxPingMs.toLong(),
                notes = notes
            )
            lobbiesFlow.value = listOf(newLobby) + lobbiesFlow.value
            return Result.success(newLobby.id)
        }

        override suspend fun joinLobbyAsChallenger(lobbyId: String, challengerTag: String): Result<Unit> {
            lobbiesFlow.value = lobbiesFlow.value.map { lobby ->
                if (lobby.id == lobbyId) {
                    lobby.copy(
                        challengerId = "user_bob",
                        challengerTag = challengerTag,
                        status = LobbyStatus.CHALLENGED.code
                    )
                } else lobby
            }
            return Result.success(Unit)
        }

        override suspend fun updateLobbyMatchState(
            lobbyId: String,
            newStatus: LobbyStatus,
            winnerTag: String?,
            clearChallenger: Boolean
        ): Result<Unit> = Result.success(Unit)

        override suspend fun updateSpectatorCount(lobbyId: String, newCount: Long): Result<Unit> =
            Result.success(Unit)

        override suspend fun deleteLobby(lobbyId: String): Result<Unit> = Result.success(Unit)

        override suspend fun sendLobbyMessage(
            lobbyId: String,
            lobbyVisibility: String,
            senderTag: String,
            text: String,
            messageType: String
        ): Result<Unit> {
            val msg = LobbyMessage(
                id = "msg_${sentMessages.size + 1}",
                lobbyId = lobbyId,
                lobbyVisibility = lobbyVisibility,
                senderId = "user_bob",
                senderTag = senderTag,
                text = text,
                messageType = messageType
            )
            sentMessages.add(msg)
            messagesFlow.value = messagesFlow.value + msg
            return Result.success(Unit)
        }
    }
}
