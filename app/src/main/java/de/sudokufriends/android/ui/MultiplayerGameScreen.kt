package de.sudokufriends.android.ui

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import de.sudokufriends.android.core.GameState
import de.sudokufriends.android.core.MoveResult
import de.sudokufriends.android.data.Repository
import de.sudokufriends.android.net.MultiplayerSession
import de.sudokufriends.android.util.GameSound
import de.sudokufriends.android.util.formatTime
import de.sudokufriends.android.util.stopHosting
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun MultiplayerGameScreen(
    session: MultiplayerSession,
    repository: Repository,
    navController: NavController,
) {
    val puzzle = session.puzzle
    if (puzzle == null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Kein aktives Spiel. Bitte zuerst einen Raum erstellen oder beitreten.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = { navController.popBackStack() }) { Text("Zurück") }
        }
        return
    }

    val settings = remember { repository.loadSettings() }
    val context = LocalContext.current
    val isCoop = session.mode == "COOP"
    val localGame = remember(puzzle, isCoop) { if (!isCoop) GameState(puzzle) else null }
    var snapshot by remember(puzzle) {
        mutableStateOf<BoardSnapshot?>(localGame?.let(::snapshotOf))
    }
    val coopNotes = remember(puzzle) { Array(puzzle.size * puzzle.size) { mutableSetOf<Int>() } }
    var selected by remember { mutableIntStateOf(-1) }
    var notesMode by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(true) }
    var netVersion by remember { mutableIntStateOf(0) }
    var winnerId by remember { mutableStateOf<String?>(null) }
    var completedShown by remember { mutableStateOf(false) }

    LaunchedEffect(session.messages) {
        session.messages.collectLatest { message ->
            when (message.optString("type")) {
                "move", "players" -> netVersion++
                "finished" -> {
                    winnerId = message.optString("winnerId")
                    netVersion++
                }
            }
        }
    }

    LaunchedEffect(running) {
        while (running) {
            delay(1000L)
            elapsed++
        }
    }

    LaunchedEffect(elapsed) {
        if (!isCoop && elapsed > 0 && elapsed % 5L == 0L && snapshot != null) {
            session.progress(
                filled = snapshot!!.values.count { it != 0 },
                mistakes = snapshot!!.mistakes,
                time = elapsed,
            )
        }
    }

    LaunchedEffect(snapshot?.completed) {
        if (!isCoop && snapshot?.completed == true) {
            running = false
            session.finish(elapsed, snapshot?.mistakes ?: 0)
            session.progress(
                filled = snapshot?.values?.count { it != 0 } ?: 0,
                mistakes = snapshot?.mistakes ?: 0,
                time = elapsed,
            )
        }
    }

    netVersion
    val values: IntArray = if (isCoop) {
        session.board?.copyOf() ?: puzzle.givens.copyOf()
    } else {
        snapshot?.values ?: puzzle.givens.copyOf()
    }
    val notes: List<Set<Int>> = if (isCoop) coopNotes.toList() else snapshot?.notes ?: emptyList()
    val mistakes = if (isCoop) {
        session.players.firstOrNull { it.id == session.selfId }?.mistakes ?: 0
    } else {
        snapshot?.mistakes ?: 0
    }
    val solved = if (isCoop) values.contentEquals(puzzle.solution) else snapshot?.completed == true

    LaunchedEffect(solved) {
        if (solved && !completedShown) {
            completedShown = true
            running = false
            repository.recordGame(
                won = !isCoop || winnerId == session.selfId,
                seconds = elapsed,
                variant = puzzle.variant.name,
                mistakes = mistakes,
                hints = 0,
            )
        }
    }

    Scaffold(
        topBar = {
            GameTopBar(
                title = if (isCoop) "Koop · ${puzzle.difficulty.label}" else "Rennen · ${puzzle.difficulty.label}",
                elapsed = elapsed,
                mistakes = mistakes,
                onBack = {
                    stopHosting(context)
                    navController.popBackStack()
                },
                actions = {
                    Text(
                        text = "👥 ${session.players.size}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SudokuBoard(
                puzzle = puzzle,
                values = values,
                notes = notes,
                givenMask = puzzle.givens.map { it != 0 }.toBooleanArray(),
                selected = selected.takeIf { it >= 0 },
                conflicts = if (isCoop) emptySet() else (localGame?.conflicts() ?: emptySet()),
                showMistakes = settings.showMistakes,
                highlightSame = settings.highlightSameNumber,
                highlightPeers = settings.highlightPeers,
                interactive = true,
                onSelect = { selected = it },
            )

            GameControls(
                size = puzzle.size,
                notesMode = notesMode,
                feedbackEnabled = settings.showMistakes,
                canUndo = !isCoop && (snapshot?.historySize ?: 0) > 0,
                remaining = { value ->
                    if (isCoop) {
                        val target = puzzle.solution.count { it == value }
                        (target - values.count { it == value }).coerceAtLeast(0)
                    } else {
                        localGame?.remaining(value) ?: 0
                    }
                },
                onToggleNotes = { notesMode = !notesMode },
                onToggleFeedback = { },
                onUndo = {
                    localGame?.undo()
                    snapshot = localGame?.let(::snapshotOf)
                },
                onHint = {
                    localGame?.hint()?.let { (index, _) ->
                        selected = index
                        snapshot = localGame?.let(::snapshotOf)
                    }
                },
                onErase = {
                    if (selected >= 0) {
                        if (isCoop) session.move(selected, 0) else localGame?.clearCell(selected)
                        if (isCoop) coopNotes[selected].clear() else snapshot = localGame?.let(::snapshotOf)
                    }
                },
                onNumber = { value ->
                    if (selected < 0) return@GameControls
                    if (notesMode) {
                        if (isCoop) {
                            if (value !in coopNotes[selected]) coopNotes[selected].add(value)
                            else coopNotes[selected].remove(value)
                        } else {
                            localGame?.toggleNote(selected, value)
                            snapshot = localGame?.let(::snapshotOf)
                        }
                    } else if (isCoop) {
                        session.move(selected, value)
                        coopNotes[selected].clear()
                    } else {
                        val result = localGame?.place(selected, value)
                        if (settings.soundEnabled && result != null && result != MoveResult.INVALID) {
                            GameSound.play(result != MoveResult.WRONG)
                        }
                        if (result == MoveResult.CORRECT && settings.autoNotes) {
                            localGame?.let { addAutoNotes(puzzle, it, selected, value) }
                        }
                        snapshot = localGame?.let(::snapshotOf)
                    }
                },
            )

            SectionTitle("Spieler")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                session.players.forEach { player ->
                    Card {
                        Column(Modifier.padding(12.dp)) {
                            Text(player.name.ifBlank { "Spieler" })
                            Text(
                                if (isCoop) "${player.filled} Felder" else formatTime(player.time),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (completedShown) {
        val winnerName = session.players.firstOrNull { it.id == winnerId }?.name ?: "Unbekannt"
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    when {
                        isCoop -> "Gemeinsam gelöst! 🎉"
                        winnerId == session.selfId -> "Du hast gewonnen! 🏆"
                        else -> "$winnerName gewinnt!"
                    },
                )
            },
            text = {
                Column {
                    Text("Zeit: ${formatTime(elapsed)}")
                    Text("Fehler: $mistakes")
                    if (!isCoop && winnerId == null) Text("Warte auf die anderen Spieler …")
                }
            },
            confirmButton = {
                Button(onClick = {
                    stopHosting(context)
                    navController.popBackStack()
                }) { Text("Zurück zum Menü") }
            },
        )
    }
}
