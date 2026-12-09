package de.sudokufriends.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.net.ConnectionState
import de.sudokufriends.android.net.MultiplayerSession
import de.sudokufriends.android.util.isHosting
import de.sudokufriends.android.util.localIpAddress
import de.sudokufriends.android.util.stopHosting
import de.sudokufriends.android.util.variantLabel
import kotlinx.coroutines.flow.collectLatest

private fun friendlyConnectionMessage(raw: String, url: String): String {
    val reason = when {
        raw.contains("failed to connect", ignoreCase = true) ||
            raw.contains("refused", ignoreCase = true) ->
            "Der Server antwortet nicht. Starte server.py auf deinem PC und prüfe, " +
                "ob das Gerät im selben WLAN ist."
        raw.contains("timeout", ignoreCase = true) ->
            "Die Verbindung hat zu lange gedauert. Prüfe Firewall und Serveradresse."
        else ->
            "Die Verbindung zum Spielserver konnte nicht aufgebaut werden."
    }
    return "$reason\n\nAktuelle Adresse: $url\nAuf dem Handy muss hier die LAN-IP des PCs " +
        "stehen, zum Beispiel ws://192.168.1.20:8765."
}

@Composable
fun LobbyScreen(
    session: MultiplayerSession,
    navController: NavController,
    serverUrl: String,
) {
    val connection by session.state.collectAsState()
    var netVersion by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(session.messages) {
        session.messages.collectLatest { message ->
            if (message.optString("type") == "error") {
                error = message.optString("message", "Unbekannter Fehler")
            }
            netVersion++
        }
    }

    netVersion // Version erzwingt Neuberechnung der Spielerliste
    val roomCode = session.code
    val puzzle = session.puzzle
    val players = session.players
    val roomMode = if (session.mode == "COOP") "Kooperativ" else "Gegeneinander"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SimpleTopBar("Spielraum", onBack = {
            stopHosting(context)
            navController.popBackStack()
        })

        if (isHosting(context)) {
            val ip = localIpAddress()
            Text(
                "Gehostet auf diesem Gerät" + if (ip != null) " · $ip" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Lass die App geöffnet. Der Raum endet, wenn du den Dienst beendest.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val connectionError = (connection as? ConnectionState.Error)?.message

        if (connectionError != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Server nicht erreichbar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        friendlyConnectionMessage(connectionError, session.currentServerUrl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        connectionError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { session.connect() }) {
                            Text("Erneut versuchen")
                        }
                        Button(onClick = { navController.navigate("settings") }) {
                            Text("Einstellungen")
                        }
                    }
                }
            }
        }

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }

        if (roomCode == null && connectionError == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Raum wird erstellt …")
                    Text(
                        "Verbindung wird hergestellt …",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val code = roomCode.orEmpty()
            Text("Raumcode", style = MaterialTheme.typography.titleMedium)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Row(
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        code,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(code))
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Code kopieren")
                    }
                }
            }
            Text(
                "Teile den Link – damit übernimmt die App automatisch die Serveradresse " +
                    "und tritt dem Raum bei.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            val shareAddress = if (isHosting(context)) {
                val ip = localIpAddress()
                if (ip != null) {
                    session.currentServerUrl.replace("127.0.0.1", ip)
                } else {
                    session.currentServerUrl
                }
            } else {
                serverUrl
            }
            val shareLink = "sudokufriends://join?code=$code&server=" +
                Uri.encode(shareAddress)
            Button(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Spiel mit Sudoku Friends: $shareLink")
                }
                context.startActivity(Intent.createChooser(intent, "Raumlink teilen"))
            }) {
                Text("Raumlink teilen")
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    shareLink,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { clipboard.setText(AnnotatedString(shareLink)) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Link kopieren")
                }
            }
        }

        if (puzzle != null) {
            Text(
                "${variantLabel(puzzle.variant)} · ${puzzle.difficulty.label} · $roomMode",
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        SectionTitle("Spieler (${players.size}/8)")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            players.forEach { player ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            player.name.ifBlank { "Spieler" },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (player.id == session.selfId) {
                            Text(
                                "Du",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (session.mode == "VERSUS") {
                            Text("${player.filled} Felder")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { navController.navigate("race") },
            enabled = roomCode != null && puzzle != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Los geht's")
        }
        Text(
            "Tipp: Der Server muss erreichbar sein (Einstellungen → Serveradresse).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
