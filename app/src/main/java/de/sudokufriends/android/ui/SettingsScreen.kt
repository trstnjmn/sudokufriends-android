package de.sudokufriends.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.data.AppSettings
import de.sudokufriends.android.updater.UpdateManager

@Composable
fun SettingsScreen(
    settings: AppSettings,
    navController: NavController,
    updateManager: UpdateManager,
    onSettingsChange: (AppSettings) -> Unit,
) {
    MainScaffold(currentRoute = "settings", navController = navController) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SimpleTopBar("Einstellungen")

            SectionTitle("Design")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Das Theme gilt für die gesamte App – Menüs, Spielfeld und Räume.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM" to "System", "DARK" to "Dunkel", "LIGHT" to "Hell")
                            .forEach { (mode, label) ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = {
                                        onSettingsChange(
                                            settings.copy(
                                                themeMode = mode,
                                                darkTheme = mode != "LIGHT",
                                            ),
                                        )
                                    },
                                    label = { Text(label) },
                                )
                            }
                    }
                }
            }

            SectionTitle("Spiel")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    SettingSwitch(
                        label = "Fehler sofort anzeigen (richtig/falsch)",
                        checked = settings.showMistakes,
                        onChange = { onSettingsChange(settings.copy(showMistakes = it)) },
                    )
                    SettingSwitch(
                        label = "Gleiche Zahlen hervorheben",
                        checked = settings.highlightSameNumber,
                        onChange = { onSettingsChange(settings.copy(highlightSameNumber = it)) },
                    )
                    SettingSwitch(
                        label = "Zeile, Spalte und Block hervorheben",
                        checked = settings.highlightPeers,
                        onChange = { onSettingsChange(settings.copy(highlightPeers = it)) },
                    )
                    SettingSwitch(
                        label = "Automatische Notizen",
                        checked = settings.autoNotes,
                        onChange = { onSettingsChange(settings.copy(autoNotes = it)) },
                    )
                    SettingSwitch(
                        label = "Sound",
                        checked = settings.soundEnabled,
                        onChange = { onSettingsChange(settings.copy(soundEnabled = it)) },
                    )
                }
            }

            SectionTitle("Updates")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingSwitch(
                        label = "Automatisch nach Updates suchen",
                        checked = settings.autoUpdateCheck,
                        onChange = { onSettingsChange(settings.copy(autoUpdateCheck = it)) },
                    )
                    UpdateCard(manager = updateManager, autoCheck = false, manual = true)
                }
            }

            SectionTitle("Mehrspieler")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Serveradresse für Kooperation und 1v1. Im Emulator: ws://10.0.2.2:8765, " +
                            "auf dem Handy: die LAN-IP des Rechners mit dem Server.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = settings.serverUrl,
                        onValueChange = { onSettingsChange(settings.copy(serverUrl = it)) },
                        label = { Text("WebSocket-URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = settings.hostPort.toString(),
                        onValueChange = { value ->
                            value.toIntOrNull()?.let { port ->
                                if (port in 1024..65535) {
                                    onSettingsChange(settings.copy(hostPort = port))
                                }
                            }
                        },
                        label = { Text("Port, wenn dieses Gerät hostet") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = {
                        onSettingsChange(settings.copy(serverUrl = "ws://10.0.2.2:8765"))
                    }) {
                        Text("Standard wiederherstellen")
                    }
                }
            }

            Text(
                "Sudoku Friends für Android · Version ${updateManager.currentVersion()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
