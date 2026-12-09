package de.sudokufriends.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.content.Lessons

@Composable
fun LearnScreen(navController: NavController) {
    MainScaffold(currentRoute = "learn", navController = navController) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SimpleTopBar("Lernen")
            Text(
                "Lerne Sudoku-Techniken Schritt für Schritt – von den Grundregeln " +
                    "bis zu fortgeschrittenen Strategien.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Lessons.all.forEach { lesson ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate("learn/${lesson.id}") },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            lesson.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (lesson.tags.isNotEmpty()) {
                            Text(
                                lesson.tags.joinToString(" · ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonDetailScreen(lessonId: String, navController: NavController) {
    val lesson = Lessons.all.firstOrNull { it.id == lessonId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SimpleTopBar(title = lesson?.title ?: "Lektion", onBack = { navController.popBackStack() })
        if (lesson == null) {
            Text("Diese Lektion gibt es nicht.")
        } else {
            Text(lesson.summary, style = MaterialTheme.typography.titleMedium)
            lesson.body.split("\n\n").filter { it.isNotBlank() }.forEach { paragraph ->
                Text(
                    text = paragraph.trim(),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (lesson.tags.isNotEmpty()) {
                Text(
                    lesson.tags.joinToString(" · ") { "#$it" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
