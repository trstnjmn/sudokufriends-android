package de.sudokufriends.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.PuzzleGenerator
import de.sudokufriends.android.core.Variant
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.net.MultiplayerSession
import de.sudokufriends.android.util.variantLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SetupScreen(
    mode: String,
    navController: NavController,
    repository: Repository,
    session: MultiplayerSession,
) {
    val isJoin = mode == "join"
    val isSolo = mode == "solo"
    val title = when (mode) {
        "solo" -> "Allein spielen"
        "coop" -> "Kooperativ spielen"
        "versus" -> "Gegen Freunde spielen"
        else -> "Raum beitreten"
    }

    var variant by remember { mutableStateOf(Variant.CLASSIC) }
    var difficulty by remember { mutableStateOf(Difficulty.EASY) }
    var name by remember { mutableStateOf(repository.loadSettings().playerName) }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SimpleTopBar(title = title, onBack = { navController.popBackStack() })

        if (!isJoin) {
            SectionTitle("Rätseltyp")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Variant.entries.forEach { option ->
                    FilterChip(
                        selected = variant == option,
                        onClick = {
                            variant = option
                            val options = Difficulty.forVariant(option)
                            if (difficulty !in options) difficulty = options.first()
                        },
                        label = { Text(variantLabel(option)) },
                    )
                }
            }

            SectionTitle("Schwierigkeit")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.forVariant(variant).forEach { option ->
                    FilterChip(
                        selected = difficulty == option,
                        onClick = { difficulty = option },
                        label = { Text(option.label) },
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
            Text(
                "Öffne den Link eines Freundes und gib den 6-stelligen Code ein.",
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

        Spacer(Modifier.height(8.dp))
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
                            session.join(code, name.ifBlank { "Gast" })
                            navController.navigate("lobby")
                        } else if (isSolo) {
                            navController.navigate("game/${variant.name}/${difficulty.name}")
                        } else {
                            val puzzle = withContext(Dispatchers.Default) {
                                PuzzleGenerator.generate(variant, difficulty)
                            }
                            val networkMode = if (mode == "coop") "COOP" else "VERSUS"
                            session.create(networkMode, variant, difficulty, name.ifBlank { "Gast" }, puzzle)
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
