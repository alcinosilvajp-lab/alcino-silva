package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.util.EmulatorLauncher
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun EmulatorNotFoundDialog(
    fileName: String,
    documentUriString: String,
    onDismiss: () -> Unit,
    onOpenArena: () -> Unit,
    onForceSystemChooser: (uriString: String, fileName: String) -> Unit,
    onInstallEmulatorFromStore: (packageName: String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Emulador externo não detectado",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Não encontramos o GGPOZ, RetroArch ou Lemuroid registrado para abrir \"$fileName\" automaticamente.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Você pode testar os controles touch e a IA Adaptativa agora mesmo na Arena do app, tentar o seletor manual do Android (se já tiver um emulador instalado) ou baixar um emulador compatível na Play Store:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        onOpenArena()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPulse,
                        contentColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fallback_open_arena_button")
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Testar Controles e IA na Arena")
                }

                OutlinedButton(
                    onClick = { onForceSystemChooser(documentUriString, fileName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fallback_system_chooser_button")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Forçar Seletor do Android")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onInstallEmulatorFromStore(EmulatorLauncher.PACKAGE_LEMUROID) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fallback_install_lemuroid_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lemuroid")
                    }
                    OutlinedButton(
                        onClick = { onInstallEmulatorFromStore(EmulatorLauncher.PACKAGE_RETROARCH_64) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fallback_install_retroarch_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RetroArch")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("fallback_close_dialog_button")
            ) {
                Text("Fechar")
            }
        }
    )
}
