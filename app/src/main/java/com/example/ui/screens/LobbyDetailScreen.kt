package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.LobbyMessage
import com.example.data.model.LobbyStatus
import com.example.data.model.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LobbyStatusBadge
import com.example.ui.components.SystemBadge
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyDetailScreen(
    lobby: ArcadeLobby?,
    messagesState: UiState<List<LobbyMessage>>,
    currentUserId: String,
    onBack: () -> Unit,
    onChallenge: (ArcadeLobby) -> Unit,
    onUpdateStatus: (ArcadeLobby, LobbyStatus, String?, Boolean) -> Unit,
    onToggleSpectate: (ArcadeLobby, Boolean) -> Unit,
    onDeleteLobby: (String) -> Unit,
    onSendMessage: (ArcadeLobby, String) -> Unit,
    onOpenArenaTraining: () -> Unit,
    modifier: Modifier = Modifier
) {
    var messageInput by remember { mutableStateOf("") }
    var isSpectating by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = lobby?.gameTitle ?: "Sala Arcade",
                    maxLines = 1
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("lobby_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar"
                    )
                }
            },
            actions = {
                if (lobby != null && lobby.hostId == currentUserId) {
                    IconButton(
                        onClick = { onDeleteLobby(lobby.id) },
                        modifier = Modifier.testTag("delete_lobby_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Excluir Sala",
                            tint = CrimsonAlert
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        if (lobby == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Esta sala foi encerrada ou removida.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        val system = ArcadeSystem.fromRaw(lobby.system)
        val status = LobbyStatus.fromRaw(lobby.status)
        val isHost = lobby.hostId == currentUserId
        val isChallenger = lobby.challengerId == currentUserId

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SystemBadge(system = system)
                        LobbyStatusBadge(status = status)
                    }
                    Text(
                        text = "${lobby.region} • ${lobby.rollbackFrames}f Rollback",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("J1 (ANFITRIÃO)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(
                            text = lobby.hostTag,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonMagenta,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("J2 (DESAFIANTE)", style = MaterialTheme.typography.labelSmall, color = ArcadeAmber)
                        Text(
                            text = lobby.challengerTag.ifBlank { "Aguardando..." },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (lobby.challengerTag.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (lobby.winnerTag.isNotBlank()) {
                    Surface(
                        color = EmeraldPulse.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldPulse),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = EmeraldPulse
                            )
                            Text(
                                text = "Vencedor declarado: ${lobby.winnerTag}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPulse
                            )
                        }
                    }
                }

                if (!status.isTerminal) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isHost && status == LobbyStatus.OPEN) {
                            Button(
                                onClick = { onChallenge(lobby) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_challenge_button")
                            ) {
                                Icon(Icons.Default.SportsMma, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Desafiar J1")
                            }
                        }

                        if (isHost && status == LobbyStatus.CHALLENGED) {
                            Button(
                                onClick = { onUpdateStatus(lobby, LobbyStatus.IN_MATCH, null, false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_match_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Iniciar Partida")
                            }
                            OutlinedButton(
                                onClick = { onUpdateStatus(lobby, LobbyStatus.OPEN, null, true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Recusar")
                            }
                        }

                        if ((isHost || isChallenger) && status == LobbyStatus.IN_MATCH) {
                            Button(
                                onClick = {
                                    onUpdateStatus(lobby, LobbyStatus.FINISHED, lobby.hostTag, false)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Vitória J1")
                            }
                            if (lobby.challengerTag.isNotBlank()) {
                                Button(
                                    onClick = {
                                        onUpdateStatus(lobby, LobbyStatus.FINISHED, lobby.challengerTag, false)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Vitória J2")
                                }
                            }
                        }

                        if (!isHost && !isChallenger) {
                            OutlinedButton(
                                onClick = {
                                    val next = !isSpectating
                                    isSpectating = next
                                    onToggleSpectate(lobby, next)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSpectating) "Sair Espectador" else "Assistir (${lobby.spectatorCount})")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenArenaTraining,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Treinar nos Controles")
                        }
                        if (isHost) {
                            OutlinedButton(
                                onClick = { onUpdateStatus(lobby, LobbyStatus.CANCELLED, null, false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Encerrar Sala", color = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "CHAT DA SALA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    ErrorBanner(message = messagesState.message)
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Text(
                            text = "Nenhuma mensagem ainda. Combine a melhor de 5 ou teste os comandos!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatBubble(
                                    message = msg,
                                    isMine = msg.senderId == currentUserId
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = messageInput,
                onValueChange = { messageInput = it.take(300) },
                placeholder = { Text("Enviar mensagem na sala...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("lobby_chat_input")
            )
            IconButton(
                onClick = {
                    val trimmed = messageInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSendMessage(lobby, trimmed)
                        messageInput = ""
                    }
                },
                enabled = messageInput.trim().isNotEmpty(),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("lobby_send_chat_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Enviar",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: LobbyMessage,
    isMine: Boolean
) {
    val borderColor = when (message.messageType) {
        "challenge" -> ArcadeAmber.copy(alpha = 0.7f)
        "system" -> ElectricCyan.copy(alpha = 0.6f)
        else -> if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, borderColor),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = message.senderTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (message.messageType == "challenge") ArcadeAmber else ElectricCyan
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
