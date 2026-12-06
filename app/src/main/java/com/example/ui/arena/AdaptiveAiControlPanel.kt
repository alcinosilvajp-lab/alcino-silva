package com.example.ui.arena

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta

@Composable
fun AdaptiveAiControlPanel(
    matchState: ArenaMatchState,
    onSelectMode: (AiTrainingMode) -> Unit,
    onToggleImpossibleLock: (Boolean) -> Unit,
    onResetMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val habits = matchState.habits
    val adaptPct = (habits.effectiveAdaptation * 100).toInt()
    val isNightmare = matchState.mode == AiTrainingMode.ADAPTIVE_NIGHTMARE

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (habits.impossibleLock) CrimsonAlert.copy(alpha = 0.75f) else NeonMagenta.copy(alpha = 0.5f)
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("adaptive_ai_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = if (habits.impossibleLock) CrimsonAlert else NeonMagenta,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "OPONENTE IA ADAPTATIVA DE TREINO",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (habits.impossibleLock) CrimsonAlert else NeonMagenta
                    )
                }
                Text(
                    text = "Adaptação: $adaptPct%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (adaptPct >= 90) CrimsonAlert else ArcadeAmber
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiTrainingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = matchState.mode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.labelPt) },
                        modifier = Modifier.testTag("ai_mode_chip_${mode.name.lowercase()}")
                    )
                }
            }

            if (isNightmare) {
                LinearProgressIndicator(
                    progress = { habits.effectiveAdaptation },
                    color = if (habits.impossibleLock || adaptPct >= 90) CrimsonAlert else NeonMagenta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Leitura em tempo real dos seus hábitos:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricMini(
                                label = "Anti-Aéreo",
                                value = "${habits.antiAirReadiness}%",
                                modifier = Modifier.weight(1f)
                            )
                            MetricMini(
                                label = "Anti-Magia",
                                value = "${habits.antiFireballReadiness}%",
                                modifier = Modifier.weight(1f)
                            )
                            MetricMini(
                                label = "Parry",
                                value = "${habits.parryReadiness}%",
                                modifier = Modifier.weight(1f)
                            )
                            MetricMini(
                                label = "Punições",
                                value = "${habits.totalAiCounters}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "Dica: ↓↙←+D faz Rolamento invencível, ↓↘→+C dispara SUPER MAX (com 1 barra). Quanto mais você repete pulos, magias ou o mesmo golpe, mais rápido a IA dá Parry e pune.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onToggleImpossibleLock(!habits.impossibleLock) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (habits.impossibleLock) CrimsonAlert else NeonMagenta,
                        contentColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_impossible_ai_button")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (habits.impossibleLock) "Modo Impossível ATIVO"
                        else "Ativar 100% Impossível"
                    )
                }

                OutlinedButton(
                    onClick = onResetMemory,
                    modifier = Modifier.testTag("reset_ai_memory_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Zerar IA")
                }
            }
        }
    }
}

@Composable
private fun MetricMini(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = EmeraldPulse
        )
    }
}
