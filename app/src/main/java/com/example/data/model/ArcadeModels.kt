package com.example.data.model

import android.view.KeyEvent
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ArcadeSystem(
    val code: String,
    val displayName: String,
    val defaultLayout: ControlLayoutStyle
) {
    NEOGEO("NEOGEO", "NeoGeo MVS", ControlLayoutStyle.NEOGEO_4),
    CPS2("CPS2", "Capcom CPS-2", ControlLayoutStyle.CPS_6),
    CPS3("CPS3", "Capcom CPS-3", ControlLayoutStyle.CPS_6),
    ARCADE("ARCADE", "Arcade / FBA", ControlLayoutStyle.COMPACT);

    companion object {
        fun fromRaw(raw: String): ArcadeSystem =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: NEOGEO
    }
}

enum class ControlLayoutStyle(val code: String, val label: String, val buttonCount: Int) {
    NEOGEO_4("NEOGEO_4", "NeoGeo 4 Botões (A/B/C/D)", 4),
    CPS_6("CPS_6", "Capcom 6 Botões (LP/MP/HP/LK/MK/HK)", 6),
    COMPACT("COMPACT", "Compacto 4 Botões", 4);

    companion object {
        fun fromRaw(raw: String): ControlLayoutStyle =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: NEOGEO_4
    }
}

enum class TouchStickType(
    val code: String,
    val labelPt: String,
    val shortLabelPt: String,
    val descriptionPt: String
) {
    SANWA_OCTAGONAL(
        code = "SANWA_OCTAGONAL",
        labelPt = "Manche Arcade (8 Vias)",
        shortLabelPt = "Arcade 8V",
        descriptionPt = "Restritor octogonal clássico para meias-luas e combos precisos"
    ),
    DPAD_CROSS(
        code = "DPAD_CROSS",
        labelPt = "Direcional Cruz (D-Pad)",
        shortLabelPt = "Cruz D-Pad",
        descriptionPt = "Cruz tátil de 8 direções estilo controle de console"
    ),
    FLOATING_ANALOG(
        code = "FLOATING_ANALOG",
        labelPt = "Manche Flutuante (Livre)",
        shortLabelPt = "Flutuante",
        descriptionPt = "Acompanha onde o polegar tocar com anel vetorial"
    );

    companion object {
        fun fromRaw(raw: String): TouchStickType =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: SANWA_OCTAGONAL
    }
}

enum class TouchButtonArrangement(
    val code: String,
    val labelPt: String
) {
    CURVED_ARCADE("CURVED_ARCADE", "Arco Arcade"),
    GRID("GRID", "Grade Reta"),
    DIAMOND("DIAMOND", "Diamante");

    companion object {
        fun fromRaw(raw: String): TouchButtonArrangement =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: CURVED_ARCADE
    }
}

data class TouchControlConfig(
    val stickType: TouchStickType = TouchStickType.SANWA_OCTAGONAL,
    val buttonArrangement: TouchButtonArrangement = TouchButtonArrangement.CURVED_ARCADE,
    val stickScale: Float = 1.0f,
    val buttonScale: Float = 1.0f,
    val buttonSpacingDp: Float = 10f,
    val stickOpacity: Float = 0.85f,
    val deadzone: Float = 0.16f,
    val dynamicStick: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showUtilityButtons: Boolean = true,
    val swapSides: Boolean = false,
    val stickOffsetX: Float = 0f,
    val stickOffsetY: Float = 0f,
    val buttonsOffsetX: Float = 0f,
    val buttonsOffsetY: Float = 0f
)

enum class LobbyStatus(val code: String, val labelPt: String) {
    OPEN("open", "Aberta"),
    CHALLENGED("challenged", "Desafio Ativo"),
    IN_MATCH("in_match", "Em Partida"),
    FINISHED("finished", "Finalizada"),
    CANCELLED("cancelled", "Cancelada");

    val isTerminal: Boolean
        get() = this == FINISHED || this == CANCELLED

    companion object {
        fun fromRaw(raw: String): LobbyStatus =
            entries.firstOrNull { it.code == raw || it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class MatchResultType(val code: String, val labelPt: String) {
    WIN("WIN", "Vitória"),
    LOSS("LOSS", "Derrota"),
    DRAW("DRAW", "Empate");

    companion object {
        fun fromRaw(raw: String): MatchResultType =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: WIN
    }
}

data class ArcadeCatalogPreset(
    val title: String,
    val romShortName: String,
    val system: ArcadeSystem,
    val expectedCrcPrefix: String,
    val recommendedRollback: Int,
    val year: Int
)

object ArcadeCatalog {
    val regions = listOf("SA-East", "NA-East", "NA-West", "EU-West", "Asia-East", "Global")

    val presets = listOf(
        ArcadeCatalogPreset("The King of Fighters '98", "kof98.zip", ArcadeSystem.NEOGEO, "D154E46E", 2, 1998),
        ArcadeCatalogPreset("The King of Fighters 2002", "kof2002.zip", ArcadeSystem.NEOGEO, "A8E2B2E1", 2, 2002),
        ArcadeCatalogPreset("Garou: Mark of the Wolves", "garou.zip", ArcadeSystem.NEOGEO, "F6E5C1B0", 2, 1999),
        ArcadeCatalogPreset("Street Fighter III: 3rd Strike", "sfiii3n.zip", ArcadeSystem.CPS3, "B9C7A3D1", 2, 1999),
        ArcadeCatalogPreset("Super Street Fighter II Turbo", "ssf2t.zip", ArcadeSystem.CPS2, "7C45D092", 1, 1994),
        ArcadeCatalogPreset("Marvel vs. Capcom", "mvsc.zip", ArcadeSystem.CPS2, "44F2A11C", 3, 1998),
        ArcadeCatalogPreset("Vampire Savior", "vsav.zip", ArcadeSystem.CPS2, "9B33C81A", 2, 1997),
        ArcadeCatalogPreset("Samurai Shodown V Special", "samsh5sp.zip", ArcadeSystem.NEOGEO, "C19D44F0", 2, 2004),
        ArcadeCatalogPreset("Metal Slug X", "mslugx.zip", ArcadeSystem.NEOGEO, "E7A8129F", 3, 1999),
        ArcadeCatalogPreset("Cadillacs and Dinosaurs", "dino.zip", ArcadeSystem.ARCADE, "55D80B42", 3, 1993)
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gamerTag: String = "Jogador1",
    val region: String = "SA-East",
    val favoriteSystem: String = ArcadeSystem.NEOGEO.code,
    val bio: String = "",
    val avatarUrl: String = "",
    val eloRating: Long = 1200L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val preferredDelay: Long = 2L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RomEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileName: String = "",
    val system: String = ArcadeSystem.NEOGEO.code,
    val crc32: String = "",
    val sha1: String = "",
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val verified: Boolean = false,
    val favorite: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AllowedRomEntry(
    @DocumentId val id: String = "",
    val title: String = "",
    val fileName: String = "",
    val system: String = ArcadeSystem.NEOGEO.code,
    val sha256: String = "",
    val crc32: String = "",
    val expectedSizeBytes: Long = 0L,
    val recommendedRollback: Long = 2L,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class RomVerificationFailureReason {
    NOT_IN_ALLOWLIST,
    DISABLED_IN_ALLOWLIST,
    SIZE_MISMATCH
}

sealed interface RomVerificationResult {
    data class Verified(
        val fileName: String,
        val title: String,
        val system: ArcadeSystem,
        val sha256: String,
        val sha1: String,
        val crc32: String,
        val sizeBytes: Long,
        val allowedRom: AllowedRomEntry
    ) : RomVerificationResult

    data class Rejected(
        val fileName: String,
        val title: String,
        val system: ArcadeSystem,
        val sha256: String,
        val sha1: String,
        val crc32: String,
        val sizeBytes: Long,
        val reason: RomVerificationFailureReason,
        val matchedEntry: AllowedRomEntry? = null
    ) : RomVerificationResult
}

enum class ArcadeCommand(
    val code: String,
    val labelPt: String,
    val shortLabel: String,
    val defaultKeyCode: Int,
    val isDirectional: Boolean = false
) {
    UP("UP", "Cima (↑)", "↑", KeyEvent.KEYCODE_DPAD_UP, isDirectional = true),
    DOWN("DOWN", "Baixo (↓)", "↓", KeyEvent.KEYCODE_DPAD_DOWN, isDirectional = true),
    LEFT("LEFT", "Esquerda (←)", "←", KeyEvent.KEYCODE_DPAD_LEFT, isDirectional = true),
    RIGHT("RIGHT", "Direita (→)", "→", KeyEvent.KEYCODE_DPAD_RIGHT, isDirectional = true),
    LP("LP", "Soco Fraco / A", "A / LP", KeyEvent.KEYCODE_BUTTON_A),
    MP("MP", "Soco Médio / B", "B / MP", KeyEvent.KEYCODE_BUTTON_B),
    HP("HP", "Soco Forte / C", "C / HP", KeyEvent.KEYCODE_BUTTON_X),
    LK("LK", "Chute Fraco / D", "D / LK", KeyEvent.KEYCODE_BUTTON_Y),
    MK("MK", "Chute Médio", "MK", KeyEvent.KEYCODE_BUTTON_L1),
    HK("HK", "Chute Forte", "HK", KeyEvent.KEYCODE_BUTTON_R1),
    COIN("COIN", "Ficha / Selecionar", "FICHA", KeyEvent.KEYCODE_BUTTON_SELECT),
    START("START", "Iniciar / Pausa", "INICIAR", KeyEvent.KEYCODE_BUTTON_START);

    companion object {
        fun fromCode(raw: String): ArcadeCommand? =
            entries.firstOrNull { it.code == raw || it.name == raw }

        fun defaultMappings(): Map<ArcadeCommand, Int> =
            entries.associateWith { it.defaultKeyCode }
    }
}

@Keep
@IgnoreExtraProperties
data class ControlProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val system: String = ArcadeSystem.NEOGEO.code,
    val layoutStyle: String = ControlLayoutStyle.NEOGEO_4.code,
    val buttonScale: Double = 1.0,
    val stickOpacity: Double = 0.85,
    val deadzone: Double = 0.16,
    val hapticsEnabled: Boolean = true,
    val active: Boolean = false,
    val buttonMappings: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentTag: String = "",
    val gameTitle: String = "",
    val system: String = ArcadeSystem.NEOGEO.code,
    val result: String = MatchResultType.WIN.code,
    val avgPingMs: Long = 0L,
    val rollbackFrames: Long = 2L,
    val jitterMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArcadeLobby(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostTag: String = "",
    val gameTitle: String = "",
    val system: String = ArcadeSystem.NEOGEO.code,
    val region: String = "SA-East",
    val visibility: String = "public",
    val status: String = LobbyStatus.OPEN.code,
    val rollbackFrames: Long = 2L,
    val maxPingMs: Long = 120L,
    val spectatorCount: Long = 0L,
    val challengerId: String = "",
    val challengerTag: String = "",
    val winnerTag: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LobbyMessage(
    @DocumentId val id: String = "",
    val lobbyId: String = "",
    val lobbyVisibility: String = "public",
    val senderId: String = "",
    val senderTag: String = "",
    val text: String = "",
    val messageType: String = "chat",
    @ServerTimestamp val createdAt: Timestamp? = null
)
