package de.sudokufriends.android.core

import kotlin.math.sqrt

/** Mutable state of one game, built from a puzzle's givens and solution. */
class GameState(val puzzle: Puzzle) {

    private val cellCount = puzzle.size * puzzle.size

    val values: IntArray = puzzle.givens.copyOf()
    val givenMask: BooleanArray = BooleanArray(cellCount) { puzzle.givens[it] != 0 }
    val notes: Array<MutableSet<Int>> = Array(cellCount) { mutableSetOf() }

    private var _mistakes = 0
    val mistakes: Int get() = _mistakes

    private var _hintsUsed = 0
    val hintsUsed: Int get() = _hintsUsed

    private var _completed = false
    val completed: Boolean get() = _completed

    private data class Snapshot(
        val move: Move,
        val notes: Set<Int>,
        val mistakes: Int,
        val hintsUsed: Int,
        val completed: Boolean,
    )

    private val snapshots = mutableListOf<Snapshot>()
    val history: List<Move> get() = snapshots.map { it.move }

    fun place(index: Int, value: Int): MoveResult {
        if (!validIndex(index) || value !in 1..puzzle.size || givenMask[index]) {
            return MoveResult.INVALID
        }
        remember(index)
        values[index] = value
        notes[index].clear()
        if (value != puzzle.solution[index]) {
            _mistakes++
            return MoveResult.WRONG
        }
        _completed = isSolved()
        return if (_completed) MoveResult.COMPLETE else MoveResult.CORRECT
    }

    fun toggleNote(index: Int, value: Int) {
        if (!validIndex(index) || value !in 1..puzzle.size || givenMask[index] || values[index] != 0) {
            return
        }
        remember(index)
        if (!notes[index].add(value)) notes[index].remove(value)
    }

    fun clearCell(index: Int) {
        if (!validIndex(index) || givenMask[index] ||
            (values[index] == 0 && notes[index].isEmpty())
        ) {
            return
        }
        remember(index)
        values[index] = 0
        notes[index].clear()
        _completed = false
    }

    fun undo() {
        if (snapshots.isEmpty()) return
        val snapshot = snapshots.removeAt(snapshots.lastIndex)
        values[snapshot.move.index] = snapshot.move.value
        notes[snapshot.move.index].clear()
        notes[snapshot.move.index].addAll(snapshot.notes)
        _mistakes = snapshot.mistakes
        _hintsUsed = snapshot.hintsUsed
        _completed = snapshot.completed
    }

    fun hint(): Pair<Int, Int>? {
        val index = (0 until cellCount).firstOrNull { values[it] != puzzle.solution[it] } ?: return null
        val value = puzzle.solution[index]
        remember(index)
        values[index] = value
        notes[index].clear()
        _hintsUsed++
        _completed = isSolved()
        return Pair(index, value)
    }

    /** How many occurrences of [value] are still missing from the board. */
    fun remaining(value: Int): Int {
        if (value !in 1..puzzle.size) return 0
        var placed = 0
        for (i in 0 until cellCount) {
            if (values[i] == value && values[i] == puzzle.solution[i]) placed++
        }
        return puzzle.size - placed
    }

    /** Indices whose value occurs more than once in their row, column, box or killer cage. */
    fun conflicts(): Set<Int> {
        val result = HashSet<Int>()
        val box = sqrt(puzzle.size.toDouble()).toInt()

        fun mark(group: IntArray) {
            val first = IntArray(puzzle.size + 1) { -1 }
            for (index in group) {
                val value = values[index]
                if (value !in 1..puzzle.size) continue
                val previous = first[value]
                if (previous < 0) first[value] = index
                else {
                    result.add(previous)
                    result.add(index)
                }
            }
        }

        for (row in 0 until puzzle.size) {
            mark(IntArray(puzzle.size) { row * puzzle.size + it })
        }
        for (col in 0 until puzzle.size) {
            mark(IntArray(puzzle.size) { it * puzzle.size + col })
        }
        for (boxIndex in 0 until puzzle.size) {
            val top = (boxIndex / box) * box
            val left = (boxIndex % box) * box
            val cells = ArrayList<Int>(puzzle.size)
            for (dr in 0 until box) {
                for (dc in 0 until box) cells.add((top + dr) * puzzle.size + left + dc)
            }
            mark(cells.toIntArray())
        }
        if (puzzle.variant == Variant.KILLER) {
            for (cage in puzzle.cages) mark(cage.cells.toIntArray())
        }
        return result
    }

    /** Applies a move from another player without counting a mistake. */
    fun applyRemote(index: Int, value: Int) {
        if (!validIndex(index) || givenMask[index] || value !in 0..puzzle.size) return
        remember(index)
        values[index] = value
        if (value != 0) notes[index].clear()
        _completed = isSolved()
    }

    private fun validIndex(index: Int): Boolean = index in 0 until cellCount

    private fun remember(index: Int) {
        snapshots.add(
            Snapshot(
                move = Move(index, values[index]),
                notes = notes[index].toSet(),
                mistakes = _mistakes,
                hintsUsed = _hintsUsed,
                completed = _completed,
            ),
        )
    }

    private fun isSolved(): Boolean {
        for (i in 0 until cellCount) {
            if (values[i] != puzzle.solution[i]) return false
        }
        return true
    }
}
