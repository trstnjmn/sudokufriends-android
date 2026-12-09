@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package de.sudokufriends.android.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import de.sudokufriends.android.SudokuApp
import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.PuzzleGenerator
import de.sudokufriends.android.core.Variant
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.net.MultiplayerSession
import de.sudokufriends.android.net.host.RoomDiscovery
import de.sudokufriends.android.net.host.RoomHostService
import de.sudokufriends.android.util.variantShortLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketTimeoutException
import kotlinx.coroutines.withContext

@Composable
fun SetupScreen(
    mode: String,
    navController: NavController,
    repository: Repository,
    session: MultiplayerSession,
) {
    if (mode == "friends") {
        FriendsChoiceScreen(navController)
        return
    }

    val isJoin = mode == "join"
    val isSolo = mode == "solo"
    val isHost = mode == "host"
    val context = LocalContext.current
    val app = context.applicationContext as SudokuApp
    val title = when (mode) {
        "solo" -> "Allein spielen"
        "coop" -> "Kooperativ spielen"
        "versus" -> "Gegen Freunde spielen"
        "host" -> "Auf diesem Gerät hosten"
        else -> "Raum beitreten"
    }

    var networkMode by remember { mutableStateOf("COOP") }
    var variant by remember { mutableStateOf(Variant.CLASSIC) }
    var difficulty by remember { mutableStateOf(Difficulty.EASY) }
    var name by remember { mutableStateOf(repository.loadSettings().playerName) }
    var code by remember { mutableStateOf("") }
    var manualServer by remember { mutableStateOf(repository.loadSettings().serverUrl) }
    var discoveredServers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(isJoin) {
        if (!isJoin) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(RoomDiscovery.PORT).apply {
                    broadcast = true
                    reuseAddress = true
                    soTimeout = 1000
                }
                val buffer = ByteArray(2048)
                while (currentCoroutineContext().isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val announcement = RoomDiscovery.decode(
                        String(packet.data, 0, packet.length, Charsets.UTF_8),
                    ) ?: continue
                    val url = "ws://${announcement.address}:${announcement.port}"
                    withContext(Dispatchers.Main) {
                        discoveredServers = discoveredServers + (announcement.code to url)
                    }
                }
            } catch (_: Exception) {
                // Kein WLAN oder Port belegt -> Adresse manuell eingeben.
            } finally {
                socket?.close()
            }
        }
    }

    val discoveredServer = discoveredServers[code.trim().uppercase()]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SimpleTopBar(title = title, onBack = { navController.popBackStack() })

        if (!isJoin) {
            SectionTitle("Rätseltyp")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Variant.entries.forEach { option ->
                    FilterChip(
                        selected = variant == option,
                        onClick = {
                            variant = option
                            val options = Difficulty.forVariant(option)
                            if (difficulty !in options) difficulty = options.first()
                        },
                        label = { Text(variantShortLabel(option)) },
                    )
                }
            }

            SectionTitle("Schwierigkeit")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Difficulty.forVariant(variant).forEach { option ->
                    FilterChip(
                        selected = difficulty == option,
                        onClick = { difficulty = option },
                        label = { Text(option.label) },
                    )
                }
            }
        }

        if (isHost) {
            SectionTitle("Spielmodus")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("COOP" to "Kooperativ", "VERSUS" to "Gegeneinander").forEach { (key, label) ->
                    FilterChip(
                        selected = networkMode == key,
                        onClick = { networkMode = key },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (!isSolo) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Dein Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (isJoin) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().take(6) },
                label = { Text("Raumcode") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    capitalization = KeyboardCapitalization.Characters,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (discoveredServer != null) {
                Text(
                    "Host im WLAN gefunden: $discoveredServer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                OutlinedTextField(
                    value = manualServer,
                    onValueChange = { manualServer = it },
                    label = { Text("Serveradresse (aus dem Raumlink)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Am einfachsten öffnest du den kompletten Raumlink. Wenn ihr im " +
                        "selben WLAN seid, findet die App den Host auch allein über den Code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (isHost) {
            Text(
                "Dein Handy ist der Server: Es muss während des Spiels eingeschaltet " +
                    "bleiben und eine Benachrichtigung zeigt den Raum an. Freunde im " +
                    "selben WLAN treten direkt bei; für andere Netze eignet sich " +
                    "Tailscale oder ein Tunnel.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (!isSolo) {
            Text(
                if (mode == "coop") {
                    "Alle spielen auf einem gemeinsamen Feld und sehen Züge sofort."
                } else {
                    "Jeder löst dasselbe Rätsel auf dem eigenen Feld. Weniger Fehler und " +
                        "die beste Zeit gewinnen."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (error != null) {
            Text(text = error!!, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = {
                error = null
                busy = true
                scope.launch {
                    try {
                        if (isJoin) {
                            if (code.length != 6) {
                                error = "Bitte einen 6-stelligen Code eingeben"
                                return@launch
                            }
                            val targetServer = discoveredServer ?: manualServer
                            if (targetServer.isBlank()) {
                                error = "Serveradresse fehlt – bitte den kompletten Raumlink öffnen"
                                return@launch
                            }
                            if (targetServer != session.currentServerUrl) {
                                session.close()
                                session.configure(targetServer)
                            }
                            session.join(code, name.ifBlank { "Gast" })
                            navController.navigate("lobby")
                        } else if (isSolo) {
                            navController.navigate("game/${variant.name}/${difficulty.name}")
                        } else if (isHost) {
                            val puzzle = withContext(Dispatchers.Default) {
                                PuzzleGenerator.generate(variant, difficulty)
                            }
                            if (Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                RoomHostService.start(context)
                                withContext(Dispatchers.IO) {
                                    for (i in 0 until 50) {
                                        if (app.roomServer?.started == true) break
                                        delay(100)
                                    }
                                }
                                if (app.roomServer?.started != true) {
                                    throw IllegalStateException(
                                        app.hostError ?: "Server konnte nicht gestartet werden",
                                    )
                                }
                                session.close()
                                session.configure(
                                    "ws://127.0.0.1:${repository.loadSettings().hostPort}",
                                )
                                session.create(
                                    networkMode,
                                    variant,
                                    difficulty,
                                    name.ifBlank { "Gast" },
                                    puzzle,
                                )
                                navController.navigate("lobby")
                            }
                    } catch (e: Exception) {
                        error = "Fehler: ${e.message ?: "unbekannt"}"
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    when {
                        isJoin -> "Beitreten"
                        isSolo -> "Spiel starten"
                        isHost -> "Raum starten"
                        else -> "Raum erstellen"
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!isSolo && !isJoin) {
            Button(
                onClick = { navController.navigate("setup/join") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Ich habe schon einen Raumcode")
            }
        }
    }
}

@Composable
fun FriendsChoiceScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SimpleTopBar("Mit Freunden spielen", onBack = { navController.popBackStack() })
        Text(
            "Du brauchst keinen Server: Entweder hostest du den Raum auf diesem Gerät " +
                "oder du trittst einem Raum bei, dessen Link du erhalten hast.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { navController.navigate("setup/host") },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Raum auf diesem Gerät hosten", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dein Handy ist der Server. Freunde im selben WLAN treten direkt bei.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { navController.navigate("setup/join") },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Einem Raum beitreten", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Du hast einen Raumlink oder einen 6-stelligen Code bekommen.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
