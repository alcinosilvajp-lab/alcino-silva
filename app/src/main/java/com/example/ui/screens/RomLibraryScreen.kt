package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.AllowedRomEntry
import com.example.data.model.ArcadeCatalog
import com.example.data.model.ArcadeSystem
import com.example.data.model.InstalledEmulatorApp
import com.example.data.model.LocalFolderRom
import com.example.data.model.RemoteRomCatalogItem
import com.example.data.model.RomDownloadUiState
import com.example.data.model.RomEntry
import com.example.data.model.RomFolderConfig
import com.example.data.model.RomVerificationFailureReason
import com.example.data.model.RomVerificationResult
import com.example.data.model.UiState
import com.example.ui.components.EmptyArcadeState
import com.example.ui.components.EmulatorNotFoundDialog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LocalFolderRomsCard
import com.example.ui.components.RomJsonCatalogCard
import com.example.ui.components.SystemBadge
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta

@Composable
fun RomLibraryScreen(
    romLibraryState: UiState<List<RomEntry>>,
    allowedRomsState: UiState<List<AllowedRomEntry>>,
    romVerificationState: UiState<RomVerificationResult?>,
    romFolderConfig: RomFolderConfig,
    folderRomsState: UiState<List<LocalFolderRom>>,
    installedEmulators: List<InstalledEmulatorApp>,
    selectedEmulatorPackage: String?,
    missingEmulatorRom: Pair<String, String>?,
    jsonCatalogState: UiState<List<RemoteRomCatalogItem>>,
    romDownloadState: RomDownloadUiState,
    isImporting: Boolean,
    onImportRomUri: (android.net.Uri) -> Unit,
    onPickRomFolderUri: (android.net.Uri) -> Unit,
    onClearRomFolder: () -> Unit,
    onRefreshFolderRoms: () -> Unit,
    onSelectEmulatorPackage: (String?) -> Unit,
    onPlayRomFile: (uriString: String, fileName: String) -> Unit,
    onDismissMissingEmulator: () -> Unit,
    onOpenArena: () -> Unit,
    onForceSystemChooser: (uriString: String, fileName: String) -> Unit,
    onInstallEmulatorFromStore: (packageName: String) -> Unit,
    onVerifyFolderRom: (LocalFolderRom) -> Unit,
    onLoadJsonCatalogUrl: (String) -> Unit,
    onImportJsonCatalogUri: (android.net.Uri) -> Unit,
    onDownloadCatalogRom: (RemoteRomCatalogItem) -> Unit,
    onDismissDownloadStatus: () -> Unit,
    onClearVerificationResult: () -> Unit,
    onToggleFavorite: (RomEntry) -> Unit,
    onDeleteRom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSystem by remember { mutableStateOf<ArcadeSystem?>(null) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportRomUri(uri)
        }
    }

    val openFolderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onPickRomFolderUri(uri)
        }
    }

    val openJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportJsonCatalogUri(uri)
        }
    }

    if (missingEmulatorRom != null) {
        EmulatorNotFoundDialog(
            fileName = missingEmulatorRom.second,
            documentUriString = missingEmulatorRom.first,
            onDismiss = onDismissMissingEmulator,
            onOpenArena = onOpenArena,
            onForceSystemChooser = onForceSystemChooser,
            onInstallEmulatorFromStore = onInstallEmulatorFromStore
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LocalFolderRomsCard(
                    folderConfig = romFolderConfig,
                    folderRomsState = folderRomsState,
                    installedEmulators = installedEmulators,
                    selectedEmulatorPackage = selectedEmulatorPackage,
                    onPickFolder = { openFolderTreeLauncher.launch(null) },
                    onRefresh = onRefreshFolderRoms,
                    onSelectEmulatorPackage = onSelectEmulatorPackage,
                    onPlayRom = { rom -> onPlayRomFile(rom.documentUriString, rom.fileName) },
                    onVerifyRom = onVerifyFolderRom
                )
            }
            item {
                RomJsonCatalogCard(
                    folderConfig = romFolderConfig,
                    catalogState = jsonCatalogState,
                    downloadState = romDownloadState,
                    onPickFolder = { openFolderTreeLauncher.launch(null) },
                    onClearFolder = onClearRomFolder,
                    onLoadManifestUrl = onLoadJsonCatalogUrl,
                    onImportManifestFile = {
                        openJsonFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onDownloadRom = onDownloadCatalogRom,
                    onDismissDownloadStatus = onDismissDownloadStatus,
                    onPlayOutcome = onPlayRomFile
                )
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "VERIFICADOR SHA-256 & LISTA PERMITIDA",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Valide a integridade da ROM antes de jogar online",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "O ArcadePulse calcula a assinatura SHA-256 (junto de CRC32 e SHA-1) no próprio aparelho e compara com a lista oficial no Firestore para garantir a integridade do jogo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("*/*"))
                            },
                            enabled = !isImporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_rom_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isImporting) "Calculando SHA-256 e verificando..."
                                else "Selecionar e Verificar ROM (.zip)"
                            )
                        }
                        if (isImporting) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            when (romVerificationState) {
                is UiState.Loading -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rom_verification_loading")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "Calculando SHA-256 e consultando lista permitida no Firestore...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorBanner(message = romVerificationState.message)
                    }
                }
                is UiState.Success -> {
                    val result = romVerificationState.data
                    if (result != null) {
                        item {
                            RomVerificationStatusCard(
                                result = result,
                                onDismiss = onClearVerificationResult
                            )
                        }
                    }
                }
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
                        label = { Text("Todas") }
                    )
                    ArcadeSystem.entries.forEach { sys ->
                        FilterChip(
                            selected = selectedSystem == sys,
                            onClick = { selectedSystem = if (selectedSystem == sys) null else sys },
                            label = { Text(sys.displayName) }
                        )
                    }
                }
            }

            when (romLibraryState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item { ErrorBanner(message = romLibraryState.message) }
                }
                is UiState.Success -> {
                    val filtered = romLibraryState.data.filter {
                        selectedSystem == null || it.system == selectedSystem?.code
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyArcadeState(
                                icon = Icons.Default.FolderZip,
                                title = "Nenhuma ROM verificada ainda",
                                subtitle = "Selecione uma ROM compatível acima para validar o hash SHA-256 com a lista permitida no Firestore."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { rom ->
                            RomEntryCard(
                                rom = rom,
                                onToggleFavorite = { onToggleFavorite(rom) },
                                onDelete = { onDeleteRom(rom.id) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "JOGOS PERMITIDOS NA NUVEM (SHA-256)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }

            when (allowedRomsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                }
                is UiState.Error -> {
                    item { ErrorBanner(message = allowedRomsState.message) }
                }
                is UiState.Success -> {
                    if (allowedRomsState.data.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("empty_allowlist_card")
                            ) {
                                Text(
                                    text = "Nenhuma assinatura cadastrada na lista permitida no momento.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(allowedRomsState.data, key = { it.id }) { allowed ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("allowed_rom_card_${allowed.id}")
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
                                            text = allowed.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${allowed.fileName} • Atraso ${allowed.recommendedRollback}q",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "SHA-256: ${allowed.sha256.take(16)}...",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = EmeraldPulse
                                        )
                                    }
                                    SystemBadge(system = ArcadeSystem.fromRaw(allowed.system))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "GUIA RÁPIDO (PACOTES SUPORTADOS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcadeAmber
                )
            }

            items(ArcadeCatalog.presets) { preset ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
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
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${preset.romShortName} • ${preset.year} • Atraso rec.: ${preset.recommendedRollback}q",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SystemBadge(system = preset.system)
                    }
                }
            }
        }
    }
}

@Composable
private fun RomVerificationStatusCard(
    result: RomVerificationResult,
    onDismiss: () -> Unit
) {
    val isVerified = result is RomVerificationResult.Verified
    val accent = if (isVerified) EmeraldPulse else CrimsonAlert
    val fileName = when (result) {
        is RomVerificationResult.Verified -> result.fileName
        is RomVerificationResult.Rejected -> result.fileName
    }
    val title = when (result) {
        is RomVerificationResult.Verified -> result.title
        is RomVerificationResult.Rejected -> result.title
    }
    val sha256 = when (result) {
        is RomVerificationResult.Verified -> result.sha256
        is RomVerificationResult.Rejected -> result.sha256
    }
    val sizeBytes = when (result) {
        is RomVerificationResult.Verified -> result.sizeBytes
        is RomVerificationResult.Rejected -> result.sizeBytes
    }
    val detailText = when (result) {
        is RomVerificationResult.Verified ->
            "Assinatura SHA-256 validada na lista permitida. Atraso recomendado: ${result.allowedRom.recommendedRollback}q."
        is RomVerificationResult.Rejected -> when (result.reason) {
            RomVerificationFailureReason.NOT_IN_ALLOWLIST ->
                "Integridade não confirmada: a assinatura SHA-256 calculada não consta na lista permitida."
            RomVerificationFailureReason.DISABLED_IN_ALLOWLIST ->
                "ROM desativada ou revogada na lista permitida."
            RomVerificationFailureReason.SIZE_MISMATCH ->
                "Tamanho do arquivo diverge do tamanho oficial esperado na lista permitida."
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, accent),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isVerified) "rom_verification_verified" else "rom_verification_rejected")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isVerified) Icons.Default.VerifiedUser else Icons.Default.GppBad,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isVerified) "INTEGRIDADE VERIFICADA" else "INTEGRIDADE RECUSADA",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar resultado",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = "$title ($fileName • $sizeBytes bytes)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "SHA-256: $sha256",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = accent
            )
        }
    }
}

@Composable
private fun RomEntryCard(
    rom: RomEntry,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val system = ArcadeSystem.fromRaw(rom.system)
    val sizeMb = String.format("%.2f MB", rom.sizeBytes / (1024.0 * 1024.0))

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rom_card_${rom.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (rom.verified) Icons.Default.CheckCircle else Icons.Default.Info,
                            contentDescription = null,
                            tint = if (rom.verified) EmeraldPulse else ArcadeAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (rom.verified) "VERIFICADA" else "LOCAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rom.verified) EmeraldPulse else ArcadeAmber
                        )
                    }
                }

                Row {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (rom.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favoritar",
                            tint = if (rom.favorite) NeonMagenta else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remover",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = rom.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${rom.fileName} • $sizeMb",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rom.sha256.isNotBlank()) {
                Text(
                    text = "SHA-256: ${rom.sha256.take(20)}...",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = EmeraldPulse
                )
            }
            Text(
                text = "CRC32: ${rom.crc32}  •  SHA-1: ${rom.sha1.take(16)}...",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
        }
    }
}
