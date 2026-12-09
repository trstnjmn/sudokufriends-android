package de.sudokufriends.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.updater.UpdateManager

@Composable
fun HomeScreen(
    navController: NavController,
    repository: Repository,
    updateManager: UpdateManager,
    autoUpdate: Boolean,
) {
    val profile = remember { repository.loadProfile() }
    MainScaffold(currentRoute = "home", navController = navController) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Sudoku Friends",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Hallo, ${profile.name}! Spiele allein oder zusammen mit Freunden.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            UpdateCard(manager = updateManager, autoCheck = autoUpdate)

            HeroCard(
                title = "Allein spielen",
                subtitle = "9×9, 16×16 oder Killer – mit Notizen, Hinweisen und Timer.",
                icon = Icons.Filled.Person,
                onClick = { navController.navigate("setup/solo") },
            )
            HeroCard(
                title = "Mit Freunden spielen",
                subtitle = "Kooperativ an einem Feld oder im 1v1-Rennen gegeneinander.",
                icon = Icons.Filled.Group,
                onClick = { navController.navigate("setup/coop") },
            )
            HeroCard(
                title = "Auf diesem Gerät hosten",
                subtitle = "Dein Handy ist der Raum-Server – kein eigener Server nötig.",
                icon = Icons.Filled.Group,
                onClick = { navController.navigate("setup/host") },
            )

            SectionTitle("Schnellstart · Klassisch 9×9")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("EASY" to "Einfach", "MEDIUM" to "Mittel", "HARD" to "Schwer").forEach { (key, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { navController.navigate("game/CLASSIC/$key") },
                        label = { Text(label) },
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Kostenlos · ohne Anmeldung",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Wähle ein Rätsel, teile den Raumlink und spiele auf jedem Gerät – " +
                            "am Handy, Tablet oder Computer. Alle Rätsel und beide " +
                            "Mehrspieler-Modi sind kostenlos.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
