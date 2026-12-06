package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ArcadeCatalog
import com.example.data.model.ArcadeLobby
import com.example.data.model.ArcadeSystem
import com.example.data.model.LobbyStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyArcadeState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LobbyStatusBadge
import com.example.ui.components.SystemBadge
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbiesScreen(
    lobbiesState: UiState<List<ArcadeLobby>>,
    profileState: UiState<UserProfile?>,
    currentUserId: String,
    onOpenLobby: (String) -> Unit,
    onCreateLobby: (
        gameTitle: String,
        system: ArcadeSystem,
        region: String,
        rollbackFrames: Int,
        maxPingMs: Int,
        notes: String,
        onCreated: (String) -> Unit
    ) -> Unit,
    onQuickChallenge: (ArcadeLobby) -> Unit,
    onOpenPingLab: () -> Unit,
    onConnectGoogle: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSystem by remember { mutableStateOf<ArcadeSystem?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateSheet by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LobbyHeroCard(
                    profile = profile,
                    onCreateClick = { showCreateSheet = true },
                    onPingClick = onOpenPingLab
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filtrar jogo, anfitrião ou região") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lobby_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedSystem == null,
                        onClick = { selectedSystem = null },
                        label = { Text("Todos Sistemas") },
                        modifier = Modifier.testTag("filter_system_all")
                    )
                    ArcadeSystem.entries.forEach { sys ->
                        FilterChip(
                            selected = selectedSystem == sys,
                            onClick = { selectedSystem = if (selectedSystem == sys) null else sys },
                            label = { Text(sys.displayName) },
                            modifier = Modifier.testTag("filter_system_${sys.code.lowercase()}")
                        )
                    }
                }
            }

            when (lobbiesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        if (currentUserId.isBlank()) {
                            EmptyArcadeState(
                                icon = Icons.Default.Public,
                                title = "Modo Teste Local Ativo",
                                subtitle = "Você pode testar os controles touch, Bluetooth/USB, download e roteamento de ROMs livremente. Conecte uma conta Google quando quiser acessar lobbies online.",
                                actionLabel = "Entrar com Google",
                                onAction = onConnectGoogle
                            )
                        } else {
                            ErrorBanner(message = lobbiesState.message)
                        }
                    }
                }

                is UiState.Success -> {
                    val filtered = lobbiesState.data.filter { lobby ->
                        val matchesSystem = selectedSystem == null || lobby.system == selectedSystem?.code
                        val q = searchQuery.trim()
                        val matchesQuery = q.isEmpty() ||
                            lobby.gameTitle.contains(q, ignoreCase = true) ||
                            lobby.hostTag.contains(q, ignoreCase = true) ||
                            lobby.region.contains(q, ignoreCase = true)
                        matchesSystem && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyArcadeState(
                                icon = Icons.Default.SportsEsports,
                                title = "Nenhuma sala ativa encontrada",
                                subtitle = "Abra uma sala pública agora para desafiar outros jogadores com Rollback Netcode.",
                                actionLabel = "Criar Sala Agora",
                                onAction = { showCreateSheet = true }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { lobby ->
                            LobbyRoomCard(
                                lobby = lobby,
                                isHost = lobby.hostId == currentUserId,
                                onOpen = { onOpenLobby(lobby.id) },
                                onChallenge = { onQuickChallenge(lobby) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("create_lobby_fab")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Criar Sala")
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CreateLobbySheetContent(
                defaultRegion = profile?.region ?: "SA-East",
                defaultDelay = profile?.preferredDelay?.toInt() ?: 2,
                onDismiss = { showCreateSheet = false },
                onSubmit = { title, system, region, rollback, maxPing, notes ->
                    onCreateLobby(title, system, region, rollback, maxPing, notes) { newId ->
                        showCreateSheet = false
                        onOpenLobby(newId)
                    }
                }
            )
        }
    }
}

@Composable
private fun LobbyHeroCard(
    profile: UserProfile?,
    onCreateClick: () -> Unit,
    onPingClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(174.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_arcade_hero),
                contentDescription = "Arena ArcadePulse",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.62f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val safeTag = profile?.gamerTag?.takeIf { it.isNotBlank() } ?: "Jogador1"
                        val initial = safeTag.firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ElectricCyan
                            )
                            val avatarUrl = profile?.avatarUrl.orEmpty()
                            if (avatarUrl.startsWith("https://")) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = "Avatar de $safeTag",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "ARENA ONLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = profile?.gamerTag ?: "Carregando perfil...",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ArcadeAmber.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "ELO ${profile?.eloRating ?: 1200}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcadeAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onCreateClick,
                        modifier = Modifier.testTag("hero_create_lobby_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir Sala")
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onPingClick)
                            .testTag("hero_ping_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Analisar Ping",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Testar Ping",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyRoomCard(
    lobby: ArcadeLobby,
    isHost: Boolean,
    onOpen: () -> Unit,
    onChallenge: () -> Unit
) {
    val system = ArcadeSystem.fromRaw(lobby.system)
    val status = LobbyStatus.fromRaw(lobby.status)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (status == LobbyStatus.OPEN) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen)
            .testTag("lobby_card_${lobby.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SystemBadge(system = system)
                    LobbyStatusBadge(status = status)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Espectadores",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${lobby.spectatorCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = lobby.gameTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (lobby.challengerTag.isNotBlank()) {
                            "${lobby.hostTag} vs ${lobby.challengerTag}"
                        } else {
                            "Anfitrião: ${lobby.hostTag}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = lobby.region,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (lobby.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = lobby.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rollback ${lobby.rollbackFrames}q • Máx ${lobby.maxPingMs}ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )

                if (!isHost && status == LobbyStatus.OPEN) {
                    Button(
                        onClick = onChallenge,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("challenge_button_${lobby.id}")
                    ) {
                        Text("Desafiar")
                    }
                } else {
                    Text(
                        text = if (isHost) "Sua Sala →" else "Abrir Sala →",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateLobbySheetContent(
    defaultRegion: String,
    defaultDelay: Int,
    onDismiss: () -> Unit,
    onSubmit: (String, ArcadeSystem, String, Int, Int, String) -> Unit
) {
    var gameTitle by remember { mutableStateOf(ArcadeCatalog.presets.first().title) }
    var selectedSystem by remember { mutableStateOf(ArcadeCatalog.presets.first().system) }
    var selectedRegion by remember { mutableStateOf(defaultRegion) }
    var rollbackFrames by remember { mutableFloatStateOf(defaultDelay.toFloat().coerceIn(0f, 8f)) }
    var maxPing by remember { mutableFloatStateOf(120f) }
    var notes by remember { mutableStateOf("FT3 / FT5 amistoso") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Nova Sala Arcade",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "Atalhos de Clássicos",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcadeCatalog.presets.take(6).forEach { preset ->
                FilterChip(
                    selected = gameTitle == preset.title,
                    onClick = {
                        gameTitle = preset.title
                        selectedSystem = preset.system
                        rollbackFrames = preset.recommendedRollback.toFloat()
                    },
                    label = { Text(preset.romShortName.substringBefore('.').uppercase()) }
                )
            }
        }

        OutlinedTextField(
            value = gameTitle,
            onValueChange = { gameTitle = it.take(80) },
            label = { Text("Título do Jogo") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_lobby_game_input")
        )

        Text("Sistema", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcadeSystem.entries.forEach { sys ->
                FilterChip(
                    selected = selectedSystem == sys,
                    onClick = { selectedSystem = sys },
                    label = { Text(sys.displayName) }
                )
            }
        }

        Text("Região", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArcadeCatalog.regions.forEach { reg ->
                FilterChip(
                    selected = selectedRegion == reg,
                    onClick = { selectedRegion = reg },
                    label = { Text(reg) }
                )
            }
        }

        Text(
            text = "Atraso de Rollback: ${rollbackFrames.roundToInt()} quadros",
            style = MaterialTheme.typography.labelLarge
        )
        Slider(
            value = rollbackFrames,
            onValueChange = { rollbackFrames = it },
            valueRange = 0f..8f,
            steps = 7
        )

        Text(
            text = "Ping Máximo Aceito: ${maxPing.roundToInt()} ms",
            style = MaterialTheme.typography.labelLarge
        )
        Slider(
            value = maxPing,
            onValueChange = { maxPing = it },
            valueRange = 40f..300f,
            steps = 12
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(160) },
            label = { Text("Regras / Observações (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    if (gameTitle.trim().length >= 2) {
                        onSubmit(
                            gameTitle.trim(),
                            selectedSystem,
                            selectedRegion,
                            rollbackFrames.roundToInt(),
                            maxPing.roundToInt(),
                            notes.trim()
                        )
                    }
                },
                enabled = gameTitle.trim().length >= 2,
                modifier = Modifier
                    .weight(1f)
                    .testTag("confirm_create_lobby_button")
            ) {
                Text("Publicar Sala")
            }
        }
    }
}
