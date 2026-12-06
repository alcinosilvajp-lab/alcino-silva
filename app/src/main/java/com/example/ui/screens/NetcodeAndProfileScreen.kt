package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArcadeCatalog
import com.example.data.model.ArcadeSystem
import com.example.data.model.MatchLog
import com.example.data.model.MatchResultType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.util.NetcodePingReport
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatMetricTile
import com.example.ui.components.SystemBadge
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta
import kotlin.math.roundToInt

@Composable
fun NetcodeAndProfileScreen(
    profileState: UiState<UserProfile?>,
    pingState: UiState<NetcodePingReport?>,
    matchLogsState: UiState<List<MatchLog>>,
    onRunPingTest: () -> Unit,
    onUpdateProfile: (String, String, ArcadeSystem, String, Int) -> Unit,
    onRecordMatch: (String, String, ArcadeSystem, MatchResultType, Int, Int, Int) -> Unit,
    onSignOut: () -> Unit,
    isGuestMode: Boolean = false,
    onConnectGoogle: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    var gamerTag by remember(profile?.gamerTag) { mutableStateOf(profile?.gamerTag ?: "Jogador1") }
    var region by remember(profile?.region) { mutableStateOf(profile?.region ?: "SA-East") }
    var favSystem by remember(profile?.favoriteSystem) {
        mutableStateOf(ArcadeSystem.fromRaw(profile?.favoriteSystem ?: "NEOGEO"))
    }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio ?: "") }
    var preferredDelay by remember(profile?.preferredDelay) {
        mutableFloatStateOf((profile?.preferredDelay ?: 2L).toFloat())
    }

    var logOpponent by remember { mutableStateOf("") }
    var logGame by remember { mutableStateOf("The King of Fighters '98") }
    var logResult by remember { mutableStateOf(MatchResultType.WIN) }
    var showLogForm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (pingState is UiState.Success && pingState.data == null) {
            onRunPingTest()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Real Netcode Ping & Jitter Analyzer
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "ANALISADOR DE REDE & ROLLBACK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Latência e Oscilação em Tempo Real",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Button(
                                onClick = onRunPingTest,
                                enabled = pingState !is UiState.Loading,
                                modifier = Modifier.testTag("run_ping_test_button")
                            ) {
                                Icon(Icons.Default.NetworkCheck, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Medir")
                            }
                        }

                        when (pingState) {
                            is UiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                                    Text("Medindo latência real para servidores globais...")
                                }
                            }
                            is UiState.Error -> {
                                ErrorBanner(message = pingState.message)
                            }
                            is UiState.Success -> {
                                val report = pingState.data
                                if (report != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatMetricTile(
                                            label = "PING MÉDIO",
                                            value = "${report.avgPingMs} ms",
                                            accent = ElectricCyan,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatMetricTile(
                                            label = "OSCILAÇÃO",
                                            value = "${report.jitterMs} ms",
                                            accent = ArcadeAmber,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatMetricTile(
                                            label = "ATRASO REC.",
                                            value = "${report.recommendedRollbackFrames}q",
                                            accent = EmeraldPulse,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Text(
                                        text = "Qualidade: ${report.qualityLabel} • Entrega: ${report.packetSuccessPct}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EmeraldPulse
                                    )

                                    PingBarChart(report = report)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Player Stats & Profile Editor
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PERFIL DO JOGADOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonMagenta
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatMetricTile(
                                label = "ELO",
                                value = "${profile?.eloRating ?: 1200}",
                                accent = ArcadeAmber,
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricTile(
                                label = "VITÓRIAS",
                                value = "${profile?.wins ?: 0}",
                                accent = EmeraldPulse,
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricTile(
                                label = "DERROTAS",
                                value = "${profile?.losses ?: 0}",
                                accent = NeonMagenta,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = gamerTag,
                            onValueChange = { gamerTag = it.take(24) },
                            label = { Text("Apelido do Jogador") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_gamertag_input")
                        )

                        Text("Região Principal", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ArcadeCatalog.regions.forEach { reg ->
                                FilterChip(
                                    selected = region == reg,
                                    onClick = { region = reg },
                                    label = { Text(reg) }
                                )
                            }
                        }

                        Text("Sistema Favorito", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ArcadeSystem.entries.forEach { sys ->
                                FilterChip(
                                    selected = favSystem == sys,
                                    onClick = { favSystem = sys },
                                    label = { Text(sys.displayName) }
                                )
                            }
                        }

                        Text(
                            text = "Atraso de Rede Padrão: ${preferredDelay.roundToInt()} quadros",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = preferredDelay,
                            onValueChange = { preferredDelay = it },
                            valueRange = 0f..8f,
                            steps = 7
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(200) },
                            label = { Text("Sobre você / Personagens favoritos") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                onUpdateProfile(
                                    gamerTag,
                                    region,
                                    favSystem,
                                    bio,
                                    preferredDelay.roundToInt()
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_profile_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Salvar Perfil")
                        }
                    }
                }
            }

            // 3. Match History Log
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HISTÓRICO DE PARTIDAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    OutlinedButton(onClick = { showLogForm = !showLogForm }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (showLogForm) "Fechar" else "Registrar")
                    }
                }
            }

            if (showLogForm) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = logOpponent,
                                onValueChange = { logOpponent = it.take(30) },
                                label = { Text("Apelido do Oponente") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = logGame,
                                onValueChange = { logGame = it.take(80) },
                                label = { Text("Jogo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MatchResultType.entries.forEach { res ->
                                    FilterChip(
                                        selected = logResult == res,
                                        onClick = { logResult = res },
                                        label = { Text(res.labelPt) }
                                    )
                                }
                            }
                            val report = (pingState as? UiState.Success)?.data
                            Button(
                                onClick = {
                                    onRecordMatch(
                                        logOpponent.ifBlank { "Oponente" },
                                        logGame,
                                        favSystem,
                                        logResult,
                                        report?.avgPingMs ?: 32,
                                        preferredDelay.roundToInt(),
                                        report?.jitterMs ?: 4
                                    )
                                    logOpponent = ""
                                    showLogForm = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Salvar Partida no Histórico")
                            }
                        }
                    }
                }
            }

            when (matchLogsState) {
                is UiState.Loading -> {
                    item { CircularProgressIndicator() }
                }
                is UiState.Error -> {
                    item { ErrorBanner(message = matchLogsState.message) }
                }
                is UiState.Success -> {
                    items(matchLogsState.data, key = { it.id }) { log ->
                        val res = MatchResultType.fromRaw(log.result)
                        val resColor = when (res) {
                            MatchResultType.WIN -> EmeraldPulse
                            MatchResultType.LOSS -> CrimsonAlert
                            MatchResultType.DRAW -> ArcadeAmber
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${res.labelPt} vs ${log.opponentTag}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = resColor
                                    )
                                    Text(
                                        text = "${log.gameTitle} • ${log.avgPingMs}ms • ${log.rollbackFrames}f",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SystemBadge(system = ArcadeSystem.fromRaw(log.system))
                            }
                        }
                    }
                }
            }

            // 4. Sign In / Sign Out
            item {
                if (isGuestMode) {
                    Button(
                        onClick = onConnectGoogle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 24.dp)
                            .testTag("profile_connect_google_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.auth_sign_in_google))
                    }
                } else {
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, CrimsonAlert),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 24.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = CrimsonAlert
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out), color = CrimsonAlert)
                    }
                }
            }
        }
    }
}

@Composable
private fun PingBarChart(report: NetcodePingReport) {
    val samples = report.samples
    if (samples.isEmpty()) return

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        val barCount = samples.size
        val gap = 8.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(8f)
        val maxVal = (samples.maxOf { it.rttMs }.coerceAtLeast(60)).toFloat()

        samples.forEachIndexed { idx, sample ->
            val ratio = if (sample.success) (sample.rttMs / maxVal).coerceIn(0.08f, 1f) else 0.1f
            val barH = size.height * ratio
            val x = idx * (barWidth + gap)
            val y = size.height - barH
            val barColor = when {
                !sample.success -> CrimsonAlert
                sample.rttMs <= 45 -> EmeraldPulse
                sample.rttMs <= 95 -> ElectricCyan
                else -> ArcadeAmber
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
    }
}
