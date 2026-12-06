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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ArcadeCommand
import com.example.data.util.ConnectedGamepadInfo
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.viewmodel.CapturedHardwareKey
import com.example.ui.viewmodel.ControlsLabViewModel

@Composable
fun ControllerMappingPanel(
    buttonMappings: Map<ArcadeCommand, Int>,
    listeningCommand: ArcadeCommand?,
    lastCapturedKey: CapturedHardwareKey?,
    connectedGamepads: List<ConnectedGamepadInfo>,
    onStartListening: (ArcadeCommand) -> Unit,
    onCancelListening: () -> Unit,
    onAssignKeyCode: (ArcadeCommand, Int) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("controller_mapping_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MAPEAMENTO BLUETOOTH / USB",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Remapear Comandos do Arcade",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("reset_mappings_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Padrão")
                }
            }

            Text(
                text = if (connectedGamepads.isEmpty()) {
                    "Conecte um controle Bluetooth ou USB e toque em \"Mapear\", ou escolha o botão correspondente abaixo."
                } else {
                    "Detectado: ${connectedGamepads.joinToString { it.name }} • Toque em \"Mapear\" e pressione o botão físico."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (lastCapturedKey != null) {
                Surface(
                    color = EmeraldPulse.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldPulse.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gamepad,
                            contentDescription = null,
                            tint = EmeraldPulse,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Último comando: ${lastCapturedKey.label} (código ${lastCapturedKey.keyCode})",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPulse
                        )
                    }
                }
            }

            if (listeningCommand != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ArcadeAmber.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, ArcadeAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mapping_listen_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pressione o botão físico para ${listeningCommand.labelPt}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ArcadeAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onCancelListening,
                                colors = ButtonDefaults.textButtonColors(contentColor = ArcadeAmber),
                                modifier = Modifier.testTag("cancel_remap_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cancelar")
                            }
                        }
                        Text(
                            text = "Ou toque em um atalho de botão padrão:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ControlsLabViewModel.quickPresetKeys.forEach { (code, label) ->
                                FilterChip(
                                    selected = buttonMappings[listeningCommand] == code,
                                    onClick = { onAssignKeyCode(listeningCommand, code) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcadeCommand.entries.forEach { command ->
                    val boundCode = buttonMappings[command] ?: command.defaultKeyCode
                    val boundLabel = ControlsLabViewModel.formatKeyCodeLabel(boundCode)
                    val isListening = listeningCommand == command

                    Surface(
                        color = if (isListening) {
                            ArcadeAmber.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isListening) ArcadeAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = command.labelPt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tecla atual: $boundLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = ElectricCyan
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (isListening) onCancelListening() else onStartListening(command)
                                },
                                modifier = Modifier.testTag("remap_btn_${command.code}")
                            ) {
                                Text(if (isListening) "Aguardando..." else "Mapear")
                            }
                        }
                    }
                }
            }
        }
    }
}
