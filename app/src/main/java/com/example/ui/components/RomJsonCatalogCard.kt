package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.RemoteRomCatalogItem
import com.example.data.model.RomDownloadUiState
import com.example.data.model.RomFolderConfig
import com.example.data.model.UiState
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta

const val QUICK_ROM_JSON_URL = "https://api.npoint.io/f821dab3a32ef7c66e10"

@Composable
fun RomJsonCatalogCard(
    folderConfig: RomFolderConfig,
    catalogState: UiState<List<RemoteRomCatalogItem>>,
    downloadState: RomDownloadUiState,
    onPickFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onLoadManifestUrl: (String) -> Unit,
    onImportManifestFile: () -> Unit,
    onDownloadRom: (RemoteRomCatalogItem) -> Unit,
    onDismissDownloadStatus: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayOutcome: ((uriString: String, fileName: String) -> Unit)? = null
) {
    var manifestUrl by remember { mutableStateOf(folderConfig.lastManifestUrl) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(folderConfig.lastManifestUrl) {
        if (manifestUrl.isBlank() && folderConfig.lastManifestUrl.isNotBlank()) {
            manifestUrl = folderConfig.lastManifestUrl
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "CATÁLOGO JSON & ROTEAMENTO DE PASTAS",
                style = MaterialTheme.typography.labelSmall,
                color = NeonMagenta
            )
            Text(
                text = "Baixar ROMs de manifesto JSON e direcionar por sistema",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Informe sua própria URL HTTPS de manifesto JSON (homebrew/autorizado) ou importe um .json local. Cada ROM baixada é roteada automaticamente para a subpasta correta (neogeo/, cps2/, cps3/, arcade/).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Pasta de destino configurada:",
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
                        Text(
                            text = "Subpastas: neogeo/ • cps2/ • cps3/ • arcade/",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = onPickFolder,
                            modifier = Modifier.testTag("pick_rom_folder_button")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Escolher Pasta")
                        }
                        if (!folderConfig.treeUriString.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onClearFolder,
                                modifier = Modifier.testTag("reset_rom_folder_button")
                            ) {
                                Text("Usar Padrão")
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = {
                    manifestUrl = QUICK_ROM_JSON_URL
                    onLoadManifestUrl(QUICK_ROM_JSON_URL)
                },
                enabled = catalogState !is UiState.Loading,
                color = EmeraldPulse.copy(alpha = 0.12f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_rom_json_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Lista Rápida de ROMs (JSON)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPulse
                        )
                        Text(
                            text = QUICK_ROM_JSON_URL,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Toque para preencher o link e atualizar as ROMs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            manifestUrl = QUICK_ROM_JSON_URL
                            onLoadManifestUrl(QUICK_ROM_JSON_URL)
                        },
                        enabled = catalogState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPulse,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.testTag("quick_rom_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Baixar ROM pela lista rápida",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Baixar ROM")
                    }
                }
            }

            OutlinedTextField(
                value = manifestUrl,
                onValueChange = { manifestUrl = it },
                label = { Text("URL HTTPS do manifesto JSON") },
                placeholder = { Text(QUICK_ROM_JSON_URL) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("json_catalog_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onLoadManifestUrl(manifestUrl) },
                    enabled = catalogState !is UiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("load_json_catalog_button")
                ) {
                    Icon(Icons.Default.FolderCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Carregar JSON")
                }
                OutlinedButton(
                    onClick = onImportManifestFile,
                    enabled = catalogState !is UiState.Loading,
                    modifier = Modifier.testTag("import_json_file_button")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Arquivo .json")
                }
            }

            when (downloadState) {
                is RomDownloadUiState.Idle -> Unit
                is RomDownloadUiState.Downloading -> {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ElectricCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rom_download_progress_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val pct = downloadState.progressFraction?.let { "${(it * 100).toInt()}%" } ?: "..."
                            Text(
                                text = "Baixando ${downloadState.fileName} ($pct)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                fontWeight = FontWeight.Bold
                            )
                            val fraction = downloadState.progressFraction
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                is RomDownloadUiState.Completed -> {
                    Surface(
                        color = EmeraldPulse.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, EmeraldPulse),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rom_download_completed_card")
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
                                    text = "Download concluído e direcionado!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPulse,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Destino: ${downloadState.outcome.routedFile.displayPath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (onPlayOutcome != null) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onPlayOutcome(
                                            downloadState.outcome.routedFile.uriString,
                                            downloadState.outcome.item.fileName
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPulse,
                                        contentColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.testTag("play_downloaded_rom_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Jogar ROM baixada",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Jogar")
                                }
                            }
                            IconButton(onClick = onDismissDownloadStatus, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar aviso")
                            }
                        }
                    }
                }
                is RomDownloadUiState.Error -> {
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, CrimsonAlert),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissDownloadStatus, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar erro")
                            }
                        }
                    }
                }
            }

            when (catalogState) {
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
                            text = "Lendo manifesto JSON...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is UiState.Error -> {
                    ErrorBanner(message = catalogState.message)
                }
                is UiState.Success -> {
                    val entries = catalogState.data
                    if (entries.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            label = { Text("Filtrar jogos do JSON (${entries.size})") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("catalog_search_input")
                        )

                        val filtered = remember(entries, searchQuery) {
                            val q = searchQuery.trim().lowercase()
                            if (q.isBlank()) entries else entries.filter {
                                it.title.lowercase().contains(q) ||
                                    it.fileName.lowercase().contains(q) ||
                                    it.targetFolder.lowercase().contains(q)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val isDownloadingThis = downloadState is RomDownloadUiState.Downloading &&
                                    downloadState.itemId == item.id
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                SystemBadge(system = item.system)
                                                Text(
                                                    text = "${item.fileName} → /${item.targetFolder}/",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = ArcadeAmber,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = { onDownloadRom(item) },
                                            enabled = downloadState !is RomDownloadUiState.Downloading,
                                            modifier = Modifier.testTag("download_rom_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CloudDownload,
                                                contentDescription = "Baixar ROM ${item.title}",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isDownloadingThis) "Baixando..." else "Baixar ROM")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
