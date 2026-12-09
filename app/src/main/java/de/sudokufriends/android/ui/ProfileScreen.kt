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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.data.PlayerProfile
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.util.formatTime

@Composable
fun ProfileScreen(navController: NavController, repository: Repository) {
    var profile by remember { mutableStateOf(repository.loadProfile()) }
    var name by remember { mutableStateOf(profile.name) }
    var saved by remember { mutableStateOf(false) }

    MainScaffold(currentRoute = "profile", navController = navController) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SimpleTopBar("Profil")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(24); saved = false },
                        label = { Text("Spielername") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val finalName = name.ifBlank { "Spieler" }
                            profile = profile.copy(name = finalName)
                            repository.saveProfile(profile)
                            repository.saveSettings(
                                repository.loadSettings().copy(playerName = finalName),
                            )
                            saved = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (saved) "Gespeichert ✓" else "Namen speichern")
                    }
                }
            }

            SectionTitle("Statistik")
            val winRate = if (profile.gamesPlayed > 0) {
                (profile.gamesWon * 100) / profile.gamesPlayed
            } else 0
            val stats = listOf(
                "Gespielte Rätsel" to profile.gamesPlayed.toString(),
                "Gewonnen" to profile.gamesWon.toString(),
                " Erfolgsquote" to "$winRate %",
                "Bestzeit" to if (profile.bestTimeSeconds > 0) formatTime(profile.bestTimeSeconds) else "–",
                "Gesamtzeit" to formatTime(profile.totalSeconds),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.forEach { (label, value) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            Text(value, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                profile = PlayerProfile(name = profile.name)
                repository.saveProfile(profile)
            }) {
                Text("Statistik zurücksetzen")
            }
        }
    }
}
