package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ArcadeSystem
import com.example.data.model.ControlLayoutStyle
import com.example.data.model.TouchButtonArrangement
import com.example.data.model.TouchControlConfig
import com.example.data.model.TouchStickType
import com.example.ui.theme.ArcadeAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.NeonMagenta
import kotlin.math.roundToInt

@Composable
fun TouchControlCustomizerPanel(
    selectedSystem: ArcadeSystem,
    layoutStyle: ControlLayoutStyle,
    touchConfig: TouchControlConfig,
    isRepositionMode: Boolean,
    simulatedDelayFrames: Int,
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    onSelectStickType: (TouchStickType) -> Unit,
    onSelectLayoutStyle: (ControlLayoutStyle) -> Unit,
    onSelectArrangement: (TouchButtonArrangement) -> Unit,
    onStickScaleChange: (Float) -> Unit,
    onButtonScaleChange: (Float) -> Unit,
    onButtonSpacingChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onDeadzoneChange: (Float) -> Unit,
    onSimulatedDelayChange: (Int) -> Unit,
    onDynamicStickChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onShowUtilityButtonsChange: (Boolean) -> Unit,
    onSwapSidesChange: (Boolean) -> Unit,
    onRepositionModeChange: (Boolean) -> Unit,
    onResetPositions: () -> Unit,
    onResetTouchDefaults: () -> Unit,
    onSaveProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("touch_customizer_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CONFIGURAÇÃO COMPLETA DO TOUCH",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Manche, Botões, Posição e Sensibilidade",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onResetTouchDefaults,
                    modifier = Modifier.testTag("reset_touch_defaults_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Padrão")
                }
            }

            Text(
                text = "Opção de Manche (3 modelos)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TouchStickType.entries.forEach { stickType ->
                    val isSelected = touchConfig.stickType == stickType
                    val accent: Color = when (stickType) {
                        TouchStickType.SANWA_OCTAGONAL -> ElectricCyan
                        TouchStickType.DPAD_CROSS -> ArcadeAmber
                        TouchStickType.FLOATING_ANALOG -> EmeraldPulse
                    }
                    val icon = when (stickType) {
                        TouchStickType.SANWA_OCTAGONAL -> Icons.Default.SportsEsports
                        TouchStickType.DPAD_CROSS -> Icons.Default.Gamepad
                        TouchStickType.FLOATING_ANALOG -> Icons.Default.TouchApp
                    }
                    Surface(
                        onClick = { onSelectStickType(stickType) },
                        color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .testTag("stick_option_${stickType.code.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = stickType.labelPt,
                                tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stickType.shortLabelPt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Text(
                text = "${touchConfig.stickType.labelPt}: ${touchConfig.stickType.descriptionPt}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Text(
                text = "Botões de Ação e Formato",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ControlLayoutStyle.entries.forEach { style ->
                    FilterChip(
                        selected = layoutStyle == style,
                        onClick = { onSelectLayoutStyle(style) },
                        label = { Text(style.label) },
                        modifier = Modifier.testTag("layout_style_${style.code.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TouchButtonArrangement.entries.forEach { arr ->
                    FilterChip(
                        selected = touchConfig.buttonArrangement == arr,
                        onClick = { onSelectArrangement(arr) },
                        label = { Text(arr.labelPt) },
                        modifier = Modifier.testTag("button_arrangement_${arr.code.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Text(
                text = "Tamanho do Manche: ${String.format("%.2fx", touchConfig.stickScale)}",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = touchConfig.stickScale,
                onValueChange = onStickScaleChange,
                valueRange = 0.75f..1.40f
            )

            Text(
                text = "Tamanho dos Botões: ${String.format("%.2fx", touchConfig.buttonScale)}",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = touchConfig.buttonScale,
                onValueChange = onButtonScaleChange,
                valueRange = 0.75f..1.40f
            )

            Text(
                text = "Espaçamento entre Botões: ${touchConfig.buttonSpacingDp.roundToInt()} dp",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = touchConfig.buttonSpacingDp,
                onValueChange = onButtonSpacingChange,
                valueRange = 4f..20f
            )

            Text(
                text = "Opacidade do Controle: ${(touchConfig.stickOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = touchConfig.stickOpacity,
                onValueChange = onOpacityChange,
                valueRange = 0.25f..1.0f
            )

            Text(
                text = "Zona Morta (Sensibilidade): ${(touchConfig.deadzone * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = touchConfig.deadzone,
                onValueChange = onDeadzoneChange,
                valueRange = 0.05f..0.40f
            )

            Text(
                text = "Simular Atraso de Rede: ${simulatedDelayFrames}q",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = simulatedDelayFrames.toFloat(),
                onValueChange = { onSimulatedDelayChange(it.roundToInt()) },
                valueRange = 0f..8f,
                steps = 7
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Surface(
                color = if (isRepositionMode) NeonMagenta.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (isRepositionMode) NeonMagenta else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.OpenWith, contentDescription = null, tint = NeonMagenta)
                            Column {
                                Text("Mover Manche e Botões na Tela", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isRepositionMode) "Arraste o manche ou os botões livremente abaixo" else "Ative para arrastar para onde preferir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isRepositionMode,
                            onCheckedChange = onRepositionModeChange,
                            modifier = Modifier.testTag("reposition_mode_switch")
                        )
                    }
                    if (touchConfig.stickOffsetX != 0f || touchConfig.stickOffsetY != 0f ||
                        touchConfig.buttonsOffsetX != 0f || touchConfig.buttonsOffsetY != 0f
                    ) {
                        OutlinedButton(
                            onClick = onResetPositions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_touch_positions_button")
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Centralizar Posições")
                        }
                    }
                }
            }

            TouchToggleRow(
                label = "Inverter Lados (Modo Canhoto)",
                checked = touchConfig.swapSides,
                onCheckedChange = onSwapSidesChange,
                testTag = "swap_sides_switch"
            )
            TouchToggleRow(
                label = if (touchConfig.stickType == TouchStickType.FLOATING_ANALOG) {
                    "Manche Dinâmico (sempre ativo no Flutuante)"
                } else {
                    "Manche Dinâmico (acompanha o polegar)"
                },
                checked = touchConfig.dynamicStick || touchConfig.stickType == TouchStickType.FLOATING_ANALOG,
                enabled = touchConfig.stickType != TouchStickType.FLOATING_ANALOG,
                onCheckedChange = onDynamicStickChange,
                testTag = "dynamic_stick_switch"
            )
            TouchToggleRow(
                label = "Mostrar Botões FICHA e INICIAR",
                checked = touchConfig.showUtilityButtons,
                onCheckedChange = onShowUtilityButtonsChange,
                testTag = "utility_buttons_switch"
            )
            TouchToggleRow(
                label = "Vibração Tátil",
                checked = touchConfig.hapticsEnabled,
                onCheckedChange = onHapticsChange,
                testTag = "haptics_switch"
            )

            OutlinedTextField(
                value = profileName,
                onValueChange = { onProfileNameChange(it.take(40)) },
                label = { Text("Nome do Perfil (${selectedSystem.displayName})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onSaveProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_control_profile_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Salvar Perfil e Mapeamento")
            }
        }
    }
}

@Composable
private fun TouchToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
