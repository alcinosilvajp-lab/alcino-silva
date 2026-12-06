package com.example.data.model

import com.example.data.util.ComputedRomInfo

data class RemoteRomCatalogItem(
    val id: String,
    val title: String,
    val fileName: String,
    val system: ArcadeSystem,
    val targetFolder: String,
    val downloadUrl: String,
    val expectedSha256: String = ""
)

data class RomFolderConfig(
    val treeUriString: String? = null,
    val displayLabel: String = "Pasta do App (ROMs/<sistema>)",
    val lastManifestUrl: String = ""
)

data class RoutedRomFile(
    val displayPath: String,
    val uriString: String,
    val systemFolder: String,
    val isExternalTree: Boolean
)

data class RomDownloadOutcome(
    val item: RemoteRomCatalogItem,
    val computed: ComputedRomInfo,
    val verificationResult: RomVerificationResult?,
    val routedFile: RoutedRomFile
)

sealed interface RomDownloadUiState {
    data object Idle : RomDownloadUiState
    data class Downloading(
        val itemId: String,
        val title: String,
        val fileName: String,
        val progressFraction: Float?
    ) : RomDownloadUiState
    data class Completed(
        val outcome: RomDownloadOutcome
    ) : RomDownloadUiState
    data class Error(
        val message: String
    ) : RomDownloadUiState
}

data class LocalFolderRom(
    val id: String,
    val title: String,
    val fileName: String,
    val subfolder: String,
    val system: ArcadeSystem,
    val sizeBytes: Long,
    val documentUriString: String
)

data class InstalledEmulatorApp(
    val packageName: String,
    val label: String,
    val supportsDirectRomView: Boolean
)
