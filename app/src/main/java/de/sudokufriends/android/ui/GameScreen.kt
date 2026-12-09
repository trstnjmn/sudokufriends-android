package de.sudokufriends.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import de.sudokufriends.android.core.Difficulty
import de.sudokufriends.android.core.GameState
import de.sudokufriends.android.core.MoveResult
import de.sudokufriends.android.core.Puzzle
import de.sudokufriends.android.core.PuzzleGenerator
import de.sudokufriends.android.core.Variant
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.util.GameSound
import de.sudokufriends.android.util.digitLabel
import de.sudokufriends.android.util.formatTime
import de.sudokufriends.android.util.variantShortLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class BoardSnapshot(
    val values: IntArray,
    val notes: List<Set<Int>>,
    val mistakes: Int,
    val hintsUsed: Int,
    val completed: Boolean,
    val historySize: Int,
)

fun snapshotOf(game: GameState) = BoardSnapshot(
    values = game.values.copyOf(),
    notes = game.notes.map { it.toSet() },
    mistakes = game.mistakes,
    hintsUsed = game.hintsUsed,
    completed = game.completed,
    historySize = game.history.size,
)

@Composable
fun SoloGameScreen(
    variant: Variant,
    difficulty: Difficulty,
    repository: Repository,
    navController: NavController,
) {
    val settings = remember { repository.loadSettings() }
    var instantFeedback by remember { mutableStateOf(settings.showMistakes) }
    var restartKey by remember { mutableIntStateOf(0) }
    var puzzle by remember { mutableStateOf<Puzzle?>(null) }
    var game by remember { mutableStateOf<GameState?>(null) }
    var snapshot by remember { mutableStateOf<BoardSnapshot?>(null) }
    var selected by remember { mutableIntStateOf(-1) }
    var notesMode by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(true) }
    var showWin by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(variant, difficulty, restartKey) {
        puzzle = null
        snapshot = null
        selected = -1
        elapsed = 0L
        showWin = false
        running = true
        val generated = withContext(Dispatchers.Default) {
            PuzzleGenerator.generate(variant, difficulty)
        }
        val state = GameState(generated)
        puzzle = generated
        game = state
        snapshot = snapshotOf(state)
    }

    LaunchedEffect(running, showWin) {
        while (running && !showWin && !showPause) {
            delay(1000L)
            elapsed++
        }
    }

    LaunchedEffect(snapshot?.completed) {
        if (snapshot?.completed == true) {
            running = false
            repository.recordGame(
                won = true,
                seconds = elapsed,
                variant = variant.name,
                mistakes = snapshot?.mistakes ?: 0,
                hints = snapshot?.hintsUsed ?: 0,
            )
            showWin = true
        }
    }

    Scaffold(
        topBar = {
            GameTopBar(
                title = "${variantShortLabel(variant)} · ${difficulty.label}",
                elapsed = elapsed,
                mistakes = if (instantFeedback) snapshot?.mistakes ?: 0 else 0,
                onBack = { navController.popBackStack() },
                onPause = { showPause = true },
            )
        },
    ) { padding ->
        val currentPuzzle = puzzle
        val currentGame = game
        val currentSnapshot = snapshot
        if (currentPuzzle == null || currentGame == null || currentSnapshot == null) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Neues Rätsel wird erstellt …")
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SudokuBoard(
                puzzle = currentPuzzle,
                values = currentSnapshot.values,
                notes = currentSnapshot.notes,
                givenMask = currentGame.givenMask,
                selected = selected.takeIf { it >= 0 },
                conflicts = currentGame.conflicts(),
                showMistakes = instantFeedback,
                highlightSame = settings.highlightSameNumber,
                highlightPeers = settings.highlightPeers,
                interactive = true,
                onSelect = { selected = it },
            )

            GameControls(
                size = currentPuzzle.size,
                notesMode = notesMode,
                feedbackEnabled = instantFeedback,
                canUndo = currentSnapshot.historySize > 0,
                remaining = { value -> currentGame.remaining(value) },
                onToggleNotes = { notesMode = !notesMode },
                onToggleFeedback = {
                    instantFeedback = !instantFeedback
                    repository.saveSettings(settings.copy(showMistakes = instantFeedback))
                },
                onUndo = {
                    currentGame.undo()
                    snapshot = snapshotOf(currentGame)
                },
                onHint = {
                    currentGame.hint()?.let { (index, _) ->
                        selected = index
                        snapshot = snapshotOf(currentGame)
                    }
                },
                onErase = {
                    if (selected >= 0) {
                        currentGame.clearCell(selected)
                        snapshot = snapshotOf(currentGame)
                    }
                },
                onNumber = { value ->
                    if (selected < 0) return@GameControls
                    if (notesMode) {
                        currentGame.toggleNote(selected, value)
                    } else {
                        val result = currentGame.place(selected, value)
                        if (settings.soundEnabled && result != MoveResult.INVALID) {
                            GameSound.play(result != MoveResult.WRONG)
                        }
                        if (result == MoveResult.CORRECT && settings.autoNotes) {
                            addAutoNotes(currentPuzzle, currentGame, selected, value)
                        }
                    }
                    snapshot = snapshotOf(currentGame)
                },
            )
        }
    }

    if (showWin) {
        AlertDialog(
            onDismissRequest = { showWin = false },
            title = { Text("Rätsel gelöst! 🎉") },
            text = {
                Column {
                    Text("Zeit: ${formatTime(elapsed)}")
                    Text("Fehler: ${snapshot?.mistakes ?: 0}")
                    Text("Hinweise: ${snapshot?.hintsUsed ?: 0}")
                }
            },
            confirmButton = {
                Button(onClick = { restartKey++ }) { Text("Neues Rätsel") }
            },
            dismissButton = {
                TextButton(onClick = { navController.popBackStack() }) { Text("Zurück") }
            },
        )
    }

    if (showPause) {
        AlertDialog(
            onDismissRequest = { showPause = false },
            title = { Text("Pausiert") },
            text = { Text("Die Zeit läuft gerade nicht weiter.") },
            confirmButton = {
                Button(onClick = { showPause = false }) { Text("Weiter spielen") }
            },
            dismissButton = {
                TextButton(onClick = { navController.popBackStack() }) { Text("Spiel beenden") }
            },
        )
    }
}

fun addAutoNotes(puzzle: Puzzle, game: GameState, index: Int, value: Int) {
    val size = puzzle.size
    val row = index / size
    val col = index % size
    val side = kotlin.math.sqrt(size.toDouble()).toInt()
    for (i in 0 until size * size) {
        if (game.givenMask[i] || game.values[i] != 0 || value in game.notes[i]) continue
        val r = i / size
        val c = i % size
        val sameUnit = r == row || c == col ||
            (r / side == row / side && c / side == col / side)
        if (sameUnit) game.toggleNote(i, value)
    }
}

@Composable
fun GameTopBar(
    title: String,
    elapsed: Long,
    mistakes: Int,
    onBack: () -> Unit,
    onPause: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    SimpleTopBar(
        title = title,
        onBack = onBack,
        actions = {
            Text(
                text = formatTime(elapsed),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(end = 12.dp),
            )
            Text(
                text = "✕ $mistakes",
                style = MaterialTheme.typography.titleMedium,
                color = if (mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 4.dp),
            )
            if (onPause != null) {
                IconButton(onClick = onPause) {
                    Icon(Icons.Filled.Pause, contentDescription = "Pause")
                }
            }
            actions()
        },
    )
}

@Composable
fun GameControls(
    size: Int,
    notesMode: Boolean,
    feedbackEnabled: Boolean,
    canUndo: Boolean,
    remaining: (Int) -> Int,
    onToggleNotes: () -> Unit,
    onToggleFeedback: () -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onErase: () -> Unit,
    onNumber: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = notesMode,
                onClick = onToggleNotes,
                label = { Text("Notizen") },
            )
            IconButton(onClick = onToggleFeedback) {
                Icon(
                    if (feedbackEnabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = if (feedbackEnabled) {
                        "Richtigkeitsprüfung ausschalten"
                    } else {
                        "Richtigkeitsprüfung einschalten"
                    },
                )
            }
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Rückgängig")
            }
            IconButton(onClick = onHint) {
                Icon(Icons.Filled.Lightbulb, contentDescription = "Hinweis")
            }
            IconButton(onClick = onErase) {
                Icon(Icons.Filled.Delete, contentDescription = "Löschen")
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (notesMode) "Notizmodus" else "Zahl setzen",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val digits = (1..size).toList()
        val perRow = if (size <= 9) 9 else 8
        for (chunk in digits.chunked(perRow)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                chunk.forEach { value ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { onNumber(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = digitLabel(value, size),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = if (size <= 9) 28.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
