package com.example.ui.arena

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta

data class InputTapeEntry(
    val directionNumpad: Int,
    val buttons: String,
    val frames: Int
)

@Composable
fun ArenaCombatCanvas(
    matchState: ArenaMatchState,
    inputTape: List<InputTapeEntry>,
    simulatedDelayFrames: Int,
    modifier: Modifier = Modifier,
    floorFraction: Float = 0.82f,
    stageTitle: String? = null
) {
    val adaptPct = (matchState.habits.effectiveAdaptation * 100).toInt()
    val playerHpFraction = (matchState.player.hp.toFloat() / matchState.player.maxHp).coerceIn(0f, 1f)
    val aiHpFraction = (matchState.ai.hp.toFloat() / matchState.ai.maxHp).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .testTag("arena_combat_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF090F20), Color(0xFF141D3C), Color(0xFF070B14))
                )
            )

            // Perspective arcade floor grid
            val floorY = h * floorFraction
            val yScale = floorY / FighterState.GROUND_Y
            drawLine(
                color = ElectricCyan.copy(alpha = 0.55f),
                start = Offset(0f, floorY),
                end = Offset(w, floorY),
                strokeWidth = 2.dp.toPx()
            )
            for (i in 1..10) {
                val gx = w * (i / 11f)
                drawLine(
                    color = ElectricCyan.copy(alpha = 0.16f),
                    start = Offset(gx, floorY),
                    end = Offset(gx + (gx - w / 2f) * 0.45f, h),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Draw Player Fighter
            drawFighter(
                fighter = matchState.player,
                baseColor = ElectricCyan,
                accentColor = EmeraldPulse,
                adaptationGlow = 0f,
                canvasW = w,
                yScale = yScale
            )

            // Draw AI Boss Fighter (glows stronger as adaptation nears 100%)
            val aiGlow = if (matchState.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE) {
                matchState.habits.effectiveAdaptation
            } else {
                0f
            }
            drawFighter(
                fighter = matchState.ai,
                baseColor = if (matchState.habits.impossibleLock) CrimsonAlert else NeonMagenta,
                accentColor = ArcadeAmber,
                adaptationGlow = aiGlow,
                canvasW = w,
                yScale = yScale
            )

            // Draw Projectiles
            matchState.projectiles.forEach { proj ->
                val cx = w * proj.x
                val cy = proj.y * yScale
                val mainColor = if (proj.fromPlayer) ElectricCyan else NeonMagenta
                val outerRadius = if (proj.isSuper) 26.dp.toPx() else 17.dp.toPx()
                val innerRadius = if (proj.isSuper) 13.dp.toPx() else 8.dp.toPx()
                drawCircle(
                    color = mainColor.copy(alpha = 0.35f),
                    radius = outerRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (proj.isSuper) ArcadeAmber else mainColor,
                    radius = innerRadius * 1.25f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = innerRadius * 0.7f,
                    center = Offset(cx, cy)
                )
            }
        }

        // Top Arcade Fighting HUD: HP Bars + Adaptation Badge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Player HP + Meter
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "VOCÊ (${matchState.playerRoundsWon}V)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                        Text(
                            text = "MAX ${matchState.player.powerGauge / 100}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ArcadeAmber
                        )
                    }
                    LinearProgressIndicator(
                        progress = { playerHpFraction },
                        color = if (playerHpFraction > 0.3f) EmeraldPulse else CrimsonAlert,
                        trackColor = Color(0xFF1B243A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                // Center Adaptation Badge
                Surface(
                    color = Color(0xDD0B1120),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (matchState.habits.impossibleLock || adaptPct >= 90) CrimsonAlert else ArcadeAmber
                    )
                ) {
                    Text(
                        text = if (matchState.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE) {
                            "IA $adaptPct%"
                        } else {
                            matchState.mode.shortLabelPt.uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (matchState.habits.impossibleLock || adaptPct >= 90) CrimsonAlert else ArcadeAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // AI Boss HP + Meter
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "MAX ${matchState.ai.powerGauge / 100}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ArcadeAmber
                        )
                        Text(
                            text = "IA BOSS (${matchState.aiRoundsWon}V)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (matchState.habits.impossibleLock) CrimsonAlert else NeonMagenta
                        )
                    }
                    LinearProgressIndicator(
                        progress = { aiHpFraction },
                        color = if (matchState.habits.impossibleLock) CrimsonAlert else NeonMagenta,
                        trackColor = Color(0xFF1B243A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            // Live AI Adaptation Readout Pill
            Surface(
                color = Color(0xC8090F1E),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (matchState.habits.impossibleLock) CrimsonAlert.copy(alpha = 0.7f)
                    else NeonMagenta.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                val bannerText = if (!stageTitle.isNullOrBlank()) {
                    "[$stageTitle] ${matchState.aiReadoutBanner}"
                } else {
                    matchState.aiReadoutBanner
                }
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcadeAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Input Tape (bottom-left above floor)
        if (inputTape.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
                    .background(Color(0xAA070D19), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text("COMANDOS", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                inputTape.take(4).forEach { entry ->
                    Text(
                        text = "${numpadArrow(entry.directionNumpad)} ${entry.buttons} (${entry.frames}q)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                }
            }
        }

        // Combo & Delay Badge (bottom-right)
        Surface(
            color = Color(0xCC070D19),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        ) {
            Text(
                text = "COMBO ${matchState.player.comboCounter} • CONTRA ${matchState.habits.totalAiCounters} • ${simulatedDelayFrames}q",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun DrawScope.drawFighter(
    fighter: FighterState,
    baseColor: Color,
    accentColor: Color,
    adaptationGlow: Float,
    canvasW: Float,
    yScale: Float
) {
    val px = canvasW * fighter.x
    val py = fighter.y * yScale
    val crouchFactor = if (fighter.action == FighterAction.CROUCH || fighter.action == FighterAction.ROLL_EVADE) 0.65f else 1f
    val bodyH = 52.dp.toPx() * crouchFactor
    val bodyW = 34.dp.toPx()

    val bodyColor = when {
        fighter.hitFlashFrames > 0 -> Color.White
        fighter.action == FighterAction.PARRY -> EmeraldPulse
        fighter.action == FighterAction.SUPER_MAX -> ArcadeAmber
        fighter.isInvincible -> baseColor.copy(alpha = 0.55f)
        else -> baseColor
    }

    // Extreme AI Aura
    if (adaptationGlow >= 0.65f) {
        drawCircle(
            color = baseColor.copy(alpha = 0.14f + adaptationGlow * 0.18f),
            radius = 36.dp.toPx(),
            center = Offset(px, py - bodyH * 0.55f)
        )
    }

    // Fighter Torso
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(px - bodyW / 2f, py - bodyH),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
    )

    // Head
    drawCircle(
        color = if (fighter.hitFlashFrames > 0) ArcadeAmber else Color.White,
        radius = 9.dp.toPx(),
        center = Offset(px, py - bodyH - 11.dp.toPx())
    )

    // Guard or Parry Shield
    val dir = if (fighter.facingRight) 1f else -1f
    if (fighter.action == FighterAction.BLOCKING || fighter.action == FighterAction.PARRY) {
        val shieldColor = if (fighter.action == FighterAction.PARRY) EmeraldPulse else ElectricCyan
        drawArc(
            color = shieldColor,
            startAngle = if (fighter.facingRight) -65f else 115f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(px - 26.dp.toPx(), py - bodyH - 8.dp.toPx()),
            size = Size(52.dp.toPx(), bodyH + 12.dp.toPx()),
            style = Stroke(width = 3.5.dp.toPx())
        )
    }

    // Strike / Special visual slash
    if (fighter.action in setOf(
            FighterAction.ATTACK_LIGHT,
            FighterAction.ATTACK_HEAVY,
            FighterAction.SPECIAL_DP,
            FighterAction.SPECIAL_RUSH,
            FighterAction.SUPER_MAX
        )
    ) {
        val reach = when (fighter.action) {
            FighterAction.ATTACK_LIGHT -> 26.dp.toPx()
            FighterAction.ATTACK_HEAVY -> 34.dp.toPx()
            else -> 40.dp.toPx()
        }
        drawCircle(
            color = accentColor.copy(alpha = 0.65f),
            radius = reach * 0.42f,
            center = Offset(px + dir * (bodyW * 0.55f + reach * 0.35f), py - bodyH * 0.65f)
        )
    }
}

private fun numpadArrow(dir: Int): String = when (dir) {
    1 -> "↙"
    2 -> "↓"
    3 -> "↘"
    4 -> "←"
    5 -> "•"
    6 -> "→"
    7 -> "↖"
    8 -> "↑"
    9 -> "↗"
    else -> "•"
}
