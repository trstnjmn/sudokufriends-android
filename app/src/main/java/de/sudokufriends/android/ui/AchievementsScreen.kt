package de.sudokufriends.android.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.content.Achievements
import de.sudokufriends.android.data.Repository

@Composable
fun AchievementsScreen(navController: NavController, repository: Repository) {
    var profile by remember { mutableStateOf(repository.loadProfile()) }
    val context = LocalContext.current
    val achievements = remember(profile) { Achievements.all(profile) }
    val unlocked = achievements.filter { it.unlocked }

    MainScaffold(currentRoute = "achievements", navController = navController) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SimpleTopBar("Erfolge")
            Text(
                "Du hast ${unlocked.size} von ${achievements.size} Erfolgen freigeschaltet.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Button(
                onClick = { shareAchievements(context, Achievements.shareText(unlocked)) },
                modifier = Modifier.fillMaxWidth(),
                enabled = unlocked.isNotEmpty(),
            ) {
                Text("Erfolge teilen")
            }

            achievements.forEach { achievement ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (achievement.unlocked) {
                                Modifier.clickable {
                                    shareAchievements(
                                        context,
                                        "Ich habe 🏆 „${achievement.title}“ in Sudoku Friends " +
                                            "freigeschaltet! ${achievement.emoji}\n\n" +
                                            "https://github.com/trstnjmn/sudokufriends-android/releases/latest",
                                    )
                                }
                            } else {
                                Modifier
                            },
                        ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (achievement.unlocked) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (achievement.unlocked) achievement.emoji else "🔒",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.size(44.dp),
                            textAlign = TextAlign.Center,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                achievement.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                achievement.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            ProgressBar(
                                progress = achievement.progress.toFloat() / achievement.target,
                                tint = if (achievement.unlocked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                "${achievement.progress.coerceAtMost(achievement.target)} / ${achievement.target}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (achievement.unlocked) {
                            IconButton(onClick = {
                                shareAchievements(
                                    context,
                                    "Ich habe 🏆 „${achievement.title}“ in Sudoku Friends " +
                                        "freigeschaltet! ${achievement.emoji}\n\n" +
                                        "https://github.com/trstnjmn/sudokufriends-android/releases/latest",
                                )
                            }) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = "Erfolg teilen",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, tint: androidx.compose.ui.graphics.Color) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(if (fraction <= 0f) 0.001f else fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(tint),
        )
    }
}

private fun shareAchievements(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Erfolge teilen"))
}
