package de.sudokufriends.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.sudokufriends.android.updater.UpdateInfo
import de.sudokufriends.android.updater.UpdateManager
import kotlinx.coroutines.launch

/**
 * Prüft Releases automatisch beim Start (einmal pro Tag) oder manuell,
 * lädt die APK und startet den Installer.
 */
@Composable
fun UpdateCard(
    manager: UpdateManager,
    autoCheck: Boolean,
    manual: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(autoCheck) {
        if (autoCheck && manager.shouldAutoCheck()) {
            manager.markChecked()
            checking = true
            info = runCatching { manager.check() }.getOrNull()
            checking = false
            if (info != null) showDialog = true
        }
    }

    fun checkNow() {
        scope.launch {
            checking = true
            error = null
            info = runCatching { manager.check() }.getOrElse { e ->
                error = e.message ?: "Update-Prüfung fehlgeschlagen"
                null
            }
            checking = false
            if (info != null) showDialog = true
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (manual) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Aktuelle Version", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            manager.currentVersion(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { checkNow() }, enabled = !checking) {
                        Text(if (checking) "Prüfe …" else "Jetzt prüfen")
                    }
                }
            }
        } else if (info != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Update verfügbar: ${info!!.version}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "Aktuell installiert: ${manager.currentVersion()}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Button(onClick = { showDialog = true }) { Text("Ansehen") }
                }
            }
        }

        if (error != null && !showDialog) {
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }
    }

    if (showDialog && info != null) {
        val update = info!!
        AlertDialog(
            onDismissRequest = { if (progress < 0) showDialog = false },
            title = { Text("Update ${update.version} verfügbar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Installiert: ${manager.currentVersion()}  →  Neu: ${update.version}")
                    if (update.size > 0) {
                        Text("Größe: %.1f MB".format(update.size / (1024f * 1024f)))
                    }
                    if (update.notes.isNotBlank()) {
                        Text(
                            update.notes.take(500),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (progress >= 0) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Download: $progress %")
                    }
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            if (!manager.canInstallPackages()) {
                                manager.openInstallSettings()
                                error = "Bitte „Unbekannte Apps installieren“ für Sudoku Friends erlauben und erneut tippen."
                                return@launch
                            }
                            progress = 0
                            error = null
                            try {
                                val file = manager.download(update) { progress = it }
                                if (!manager.signaturesMatch(file)) {
                                    error = "Die installierte Version hat einen anderen " +
                                        "Signaturschlüssel. Android lehnt das Update ab. " +
                                        "Bitte die alte App deinstallieren und danach erneut installieren."
                                    progress = -1
                                    manager.openUninstallSettings()
                                    return@launch
                                }
                                manager.install(file)
                                showDialog = false
                            } catch (e: Exception) {
                                error = e.message ?: "Download fehlgeschlagen"
                                progress = -1
                            }
                        }
                    },
                    enabled = progress < 0,
                ) {
                    Text("Herunterladen & installieren")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }, enabled = progress < 0) {
                    Text("Später")
                }
            },
        )
    }
}
