package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InstalledEmulatorApp
import com.example.data.model.LocalFolderRom
import com.example.data.model.RomFolderConfig
import com.example.data.model.UiState
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import java.util.Locale

@Composable
fun LocalFolderRomsCard(
    folderConfig: RomFolderConfig,
    folderRomsState: UiState<List<LocalFolderRom>>,
    installedEmulators: List<InstalledEmulatorApp>,
    selectedEmulatorPackage: String?,
    onPickFolder: () -> Unit,
    onRefresh: () -> Unit,
    onSelectEmulatorPackage: (String?) -> Unit,
    onPlayRom: (LocalFolderRom) -> Unit,
    onVerifyRom: (LocalFolderRom) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_folder_roms_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "PASTA DO EMULADOR (GGPO / ROMS)",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldPulse
            )
            Text(
                text = "Ler e rodar jogos da pasta ROMS do aparelho",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Selecione a pasta ROMS de um emulador já instalado (ex: GGPO/ROMS, RetroArch ou Lemuroid). Listamos os arquivos encontrados para verificar SHA-256 ou abrir direto no emulador.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pasta monitorada atualmente:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = folderConfig.displayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickFolder,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPulse,
                                contentColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_emulator_roms_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Selecionar Pasta ROMS",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("refresh_folder_roms_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Atualizar lista da pasta",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Atualizar")
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Abrir jogo em:",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcadeAmber
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedEmulatorPackage == null,
                        onClick = { onSelectEmulatorPackage(null) },
                        label = { Text("Seletor do Android") },
                        modifier = Modifier.testTag("emulator_chip_system_chooser")
                    )
                    installedEmulators.forEach { emulator ->
                        FilterChip(
                            selected = selectedEmulatorPackage == emulator.packageName,
                            onClick = { onSelectEmulatorPackage(emulator.packageName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.SportsEsports,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(emulator.label) },
                            modifier = Modifier.testTag("emulator_chip_${emulator.packageName}")
                        )
                    }
                }
                if (installedEmulators.isEmpty()) {
                    Text(
                        text = "Nenhum emulador conhecido foi detectado automaticamente. Ao tocar em Jogar, você poderá forçar o seletor do Android (para apps instalados fora da lista), instalar Lemuroid/RetroArch ou testar na Arena de Treino.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (folderRomsState) {
                is UiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Lendo jogos da pasta ROMS...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is UiState.Error -> {
                    ErrorBanner(message = folderRomsState.message)
                }
                is UiState.Success -> {
                    val roms = folderRomsState.data
                    if (roms.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_folder_roms_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Nenhuma ROM encontrada nesta pasta ainda.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Toque em \"Selecionar Pasta ROMS\" acima e aponte para a pasta ROMS do seu emulador (como GGPO/ROMS), ou baixe jogos pelo catálogo JSON logo abaixo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            label = { Text("Filtrar jogos da pasta (${roms.size})") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("folder_roms_search_input")
                        )

                        val filtered = remember(roms, searchQuery) {
                            val q = searchQuery.trim().lowercase()
                            if (q.isBlank()) {
                                roms
                            } else {
                                roms.filter {
                                    it.title.lowercase().contains(q) ||
                                        it.fileName.lowercase().contains(q) ||
                                        it.subfolder.lowercase().contains(q) ||
                                        it.system.displayName.lowercase().contains(q)
                                }
                            }
                        }

                        var visibleLimit by remember(searchQuery, roms.size) { mutableStateOf(20) }
                        val displayedRoms = remember(filtered, visibleLimit) {
                            filtered.take(visibleLimit)
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            displayedRoms.forEach { rom ->
                                LocalFolderRomItemRow(
                                    rom = rom,
                                    onPlay = { onPlayRom(rom) },
                                    onVerify = { onVerifyRom(rom) }
                                )
                            }
                            if (filtered.size > displayedRoms.size) {
                                OutlinedButton(
                                    onClick = { visibleLimit += 25 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("show_more_folder_roms_button")
                                ) {
                                    Text("Mostrar mais jogos (${filtered.size - displayedRoms.size} restantes)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFolderRomItemRow(
    rom: LocalFolderRom,
    onPlay: () -> Unit,
    onVerify: () -> Unit
) {
    val sizeLabel = remember(rom.sizeBytes) {
        if (rom.sizeBytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", rom.sizeBytes / (1024.0 * 1024.0))
        } else {
            val kb = (rom.sizeBytes / 1024.0).coerceAtLeast(0.1)
            String.format(Locale.US, "%.1f KB", kb)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("folder_rom_item_${rom.fileName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = rom.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val pathInfo = if (rom.subfolder.isBlank()) {
                        "${rom.fileName} • $sizeLabel"
                    } else {
                        "/${rom.subfolder}/${rom.fileName} • $sizeLabel"
                    }
                    Text(
                        text = pathInfo,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ArcadeAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                SystemBadge(system = rom.system)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onVerify,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("verify_folder_rom_${rom.fileName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Verificar")
                }
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPulse,
                        contentColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("play_folder_rom_${rom.fileName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Jogar ${rom.title}",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Jogar")
                }
            }
        }
    }
}
