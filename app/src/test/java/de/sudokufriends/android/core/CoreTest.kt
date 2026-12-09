package de.sudokufriends.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class CoreTest {

    private val knownGivens = intArrayOf(
        5, 3, 0, 0, 7, 0, 0, 0, 0,
        6, 0, 0, 1, 9, 5, 0, 0, 0,
        0, 9, 8, 0, 0, 0, 0, 6, 0,
        8, 0, 0, 0, 6, 0, 0, 0, 3,
        4, 0, 0, 8, 0, 3, 0, 0, 1,
        7, 0, 0, 0, 2, 0, 0, 0, 6,
        0, 6, 0, 0, 0, 0, 2, 8, 0,
        0, 0, 0, 4, 1, 9, 0, 0, 5,
        0, 0, 0, 0, 8, 0, 0, 7, 9,
    )

    private val knownSolution = intArrayOf(
        5, 3, 4, 6, 7, 8, 9, 1, 2,
        6, 7, 2, 1, 9, 5, 3, 4, 8,
        1, 9, 8, 3, 4, 2, 5, 6, 7,
        8, 5, 9, 7, 6, 1, 4, 2, 3,
        4, 2, 6, 8, 5, 3, 7, 9, 1,
        7, 1, 3, 9, 2, 4, 8, 5, 6,
        9, 6, 1, 5, 3, 7, 2, 8, 4,
        2, 8, 7, 4, 1, 9, 6, 3, 5,
        3, 4, 5, 2, 8, 6, 1, 7, 9,
    )

    @Test
    fun solverFindsTheUniqueSolution() {
        assertEquals(1, PuzzleSolver.countSolutions(knownGivens, 9))
        assertEquals(1, PuzzleSolver.countSolutions(knownGivens, 9, emptyList(), 5))
        val solution = PuzzleSolver.solve(knownGivens, 9)
        assertNotNull(solution)
        for (i in knownSolution.indices) assertEquals(knownSolution[i], solution!![i])
    }

    @Test
    fun solverRejectsUnsolvableAndInvalidPuzzles() {
        val conflicting = knownGivens.copyOf()
        conflicting[1] = 5 // same row as index 0
        assertEquals(0, PuzzleSolver.countSolutions(conflicting, 9))
        assertNull(PuzzleSolver.solve(conflicting, 9))

        assertEquals(0, PuzzleSolver.countSolutions(IntArray(80), 9))
        assertNull(PuzzleSolver.solve(IntArray(80), 9))
        val outOfRange = IntArray(81)
        outOfRange[0] = 17
        assertEquals(0, PuzzleSolver.countSolutions(outOfRange, 9))
        assertNull(PuzzleSolver.solve(outOfRange, 9))
        assertEquals(0, PuzzleSolver.countSolutions(knownGivens, 9, limit = 0))
    }

    @Test
    fun solverHonoursKillerCageSumAndDistinctness() {
        val givens = knownSolution.copyOf()
        givens[0] = 0
        givens[1] = 0
        val cage = Cage(listOf(0, 1), 8)
        assertEquals(1, PuzzleSolver.countSolutions(givens, 9, listOf(cage), 2))

        // Two distinct cage values cannot sum to 2, and 9 is not the solution's sum.
        assertEquals(0, PuzzleSolver.countSolutions(givens, 9, listOf(Cage(listOf(0, 1), 2)), 2))
        assertEquals(0, PuzzleSolver.countSolutions(givens, 9, listOf(Cage(listOf(0, 1), 9)), 2))

        val overlapping = listOf(Cage(listOf(0, 1), 8), Cage(listOf(1, 2), 3))
        assertEquals(0, PuzzleSolver.countSolutions(givens, 9, overlapping, 2))
    }

    @Test
    fun difficultyListsMatchVariants() {
        assertEquals(6, Difficulty.forVariant(Variant.CLASSIC).size)
        assertEquals(
            listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.EXPERT),
            Difficulty.forVariant(Variant.BIG),
        )
        assertEquals(
            listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.ADVANCED, Difficulty.HARD),
            Difficulty.forVariant(Variant.KILLER),
        )
    }

    @Test
    fun classicGeneratorProducesValidPuzzles() {
        for (difficulty in Difficulty.forVariant(Variant.CLASSIC)) {
            assertGeneratedPuzzle(PuzzleGenerator.generate(Variant.CLASSIC, difficulty))
        }
    }

    @Test
    fun bigGeneratorProducesValidPuzzles() {
        for (difficulty in Difficulty.forVariant(Variant.BIG)) {
            assertGeneratedPuzzle(PuzzleGenerator.generate(Variant.BIG, difficulty))
        }
    }

    @Test
    fun killerGeneratorProducesValidPuzzles() {
        for (difficulty in Difficulty.forVariant(Variant.KILLER)) {
            assertGeneratedPuzzle(PuzzleGenerator.generate(Variant.KILLER, difficulty))
        }
    }

    @Test
    fun gameStatePlaceWrongCorrectAndComplete() {
        val puzzle = Puzzle(Variant.CLASSIC, Difficulty.EASY, 9, knownGivens, knownSolution)
        val state = GameState(puzzle)

        assertEquals(MoveResult.INVALID, state.place(-1, 4))
        assertEquals(MoveResult.INVALID, state.place(81, 4))
        assertEquals(MoveResult.INVALID, state.place(0, 5)) // given cell
        assertEquals(MoveResult.INVALID, state.place(2, 0))

        val before = state.remaining(4)
        assertEquals(MoveResult.CORRECT, state.place(2, 4))
        assertEquals(4, state.values[2])
        assertEquals(before - 1, state.remaining(4))
        assertEquals(0, state.mistakes)

        assertEquals(MoveResult.WRONG, state.place(6, 8)) // solution[6] == 9
        assertEquals(8, state.values[6])
        assertEquals(1, state.mistakes)
        assertEquals(MoveResult.CORRECT, state.place(6, 9))

        var lastResult: MoveResult? = null
        for (i in knownGivens.indices) {
            if (knownGivens[i] == 0 && i != 2 && i != 6) {
                lastResult = state.place(i, knownSolution[i])
            }
        }
        assertEquals(MoveResult.COMPLETE, lastResult)
        assertTrue(state.completed)
        assertEquals(0, state.remaining(1))
    }

    @Test
    fun gameStateUndoRestoresValueNotesAndCounters() {
        val puzzle = Puzzle(Variant.CLASSIC, Difficulty.EASY, 9, knownGivens, knownSolution)
        val state = GameState(puzzle)

        state.toggleNote(2, 4)
        assertEquals(MoveResult.WRONG, state.place(2, 9))
        assertEquals(1, state.mistakes)
        assertEquals(2, state.history.size)
        assertEquals(Move(2, 0), state.history.last())

        state.undo()
        assertEquals(0, state.values[2])
        assertEquals(setOf(4), state.notes[2])
        assertEquals(0, state.mistakes)

        state.undo()
        assertTrue(state.notes[2].isEmpty())
        assertTrue(state.history.isEmpty())
        state.undo() // no-op
        assertTrue(state.history.isEmpty())
    }

    @Test
    fun gameStateNotesAndClearCell() {
        val puzzle = Puzzle(Variant.CLASSIC, Difficulty.EASY, 9, knownGivens, knownSolution)
        val state = GameState(puzzle)

        state.toggleNote(2, 5)
        assertTrue(state.notes[2].contains(5))
        state.toggleNote(2, 5)
        assertFalse(state.notes[2].contains(5))

        state.toggleNote(0, 7) // given cell is ignored
        assertFalse(state.notes[0].contains(7))
        state.toggleNote(2, 9)
        state.place(2, 4)
        state.toggleNote(2, 7) // occupied cell is ignored
        assertFalse(state.notes[2].contains(7))

        state.clearCell(2)
        assertEquals(0, state.values[2])
        assertTrue(state.notes[2].isEmpty())
        state.clearCell(0) // given cell is ignored
        assertEquals(5, state.values[0])
    }

    @Test
    fun gameStateHintAndApplyRemote() {
        val puzzle = Puzzle(Variant.CLASSIC, Difficulty.EASY, 9, knownGivens, knownSolution)
        val state = GameState(puzzle)

        assertEquals(Pair(2, 4), state.hint())
        assertEquals(4, state.values[2])
        assertEquals(1, state.hintsUsed)
        assertEquals(0, state.mistakes)

        state.undo()
        assertEquals(0, state.values[2])
        assertEquals(0, state.hintsUsed)

        val hinted = state.hint()!!
        state.applyRemote(hinted.first, hinted.second)
        assertEquals(knownSolution[hinted.first], state.values[hinted.first])
        assertEquals(0, state.mistakes)

        for (i in knownGivens.indices) {
            if (state.values[i] != knownSolution[i]) state.applyRemote(i, knownSolution[i])
        }
        assertTrue(state.completed)
        assertNull(state.hint())

        state.applyRemote(2, 0)
        assertFalse(state.completed)
        assertEquals(0, state.values[2])
    }

    @Test
    fun gameStateDetectsRowColumnBoxAndCageConflicts() {
        val emptyPuzzle = Puzzle(
            Variant.CLASSIC, Difficulty.EASY, 9, IntArray(81), knownSolution,
        )
        val state = GameState(emptyPuzzle)
        assertTrue(state.conflicts().isEmpty())

        state.place(0, 5)
        state.place(1, 5) // same row
        assertEquals(setOf(0, 1), state.conflicts())
        state.place(9, 5) // same column as index 0
        assertTrue(state.conflicts().containsAll(setOf(0, 1, 9)))
        state.place(10, 5) // same 3x3 box as indices 0 and 1
        assertTrue(state.conflicts().containsAll(setOf(0, 1, 9, 10)))

        val killerPuzzle = Puzzle(
            Variant.KILLER, Difficulty.EASY, 9, IntArray(81), knownSolution,
            listOf(Cage(listOf(20, 30), 3)),
        )
        val killerState = GameState(killerPuzzle)
        killerState.place(20, 1)
        killerState.place(30, 1) // different row, column and box, but duplicate in the cage
        assertEquals(setOf(20, 30), killerState.conflicts())
    }

    private fun assertGeneratedPuzzle(puzzle: Puzzle) {
        val size = puzzle.size
        val cellCount = size * size
        assertEquals(size * size, puzzle.givens.size)
        assertEquals(cellCount, puzzle.solution.size)
        assertTrue(size == 9 || size == 16)
        assertSolutionShape(puzzle.solution, size)

        for (i in 0 until cellCount) {
            assertTrue("given outside 1..$size", puzzle.givens[i] == 0 ||
                puzzle.givens[i] == puzzle.solution[i])
        }
        assertTrue(
            "puzzle has no solution",
            PuzzleSolver.countSolutions(puzzle.givens, size, puzzle.cages, 1) >= 1,
        )

        val owner = IntArray(cellCount) { -1 }
        for (cage in puzzle.cages) {
            assertTrue("empty cage", cage.cells.isNotEmpty())
            val cageValues = HashSet<Int>()
            var sum = 0
            for (cell in cage.cells) {
                assertTrue("bad cage cell", cell in 0 until cellCount)
                assertEquals("cell in two cages", -1, owner[cell])
                owner[cell] = 1
                val value = puzzle.solution[cell]
                assertTrue("duplicate cage value", cageValues.add(value))
                sum += value
            }
            assertEquals("wrong cage sum", sum, cage.sum)
            if (puzzle.variant == Variant.KILLER) {
                assertTrue("cage has no empty cell", cage.cells.any { puzzle.givens[it] == 0 })
            }
        }
        if (puzzle.variant == Variant.KILLER) assertTrue(puzzle.cages.isNotEmpty())
        else assertTrue(puzzle.cages.isEmpty())

        val solved = PuzzleSolver.solve(puzzle.givens, size, puzzle.cages)
        assertNotNull("solver failed on generated puzzle", solved)
        assertSolutionShape(solved!!, size)
        for (i in 0 until cellCount) {
            if (puzzle.givens[i] != 0) assertEquals(puzzle.givens[i], solved[i])
        }

        val game = GameState(puzzle)
        for (i in 0 until cellCount) {
            if (game.givenMask[i]) assertEquals(puzzle.givens[i], game.values[i])
            else assertEquals(0, game.values[i])
        }
        assertTrue(game.conflicts().isEmpty())
        assertEquals(0, game.mistakes)
    }

    private fun assertSolutionShape(solution: IntArray, size: Int) {
        val box = sqrt(size.toDouble()).toInt()
        fun checkGroup(cells: IntArray) {
            val seen = BooleanArray(size + 1)
            for (cell in cells) {
                val value = solution[cell]
                assertTrue("value $value outside 1..$size", value in 1..size)
                assertFalse("duplicate $value in group", seen[value])
                seen[value] = true
            }
        }
        for (row in 0 until size) {
            checkGroup(IntArray(size) { row * size + it })
        }
        for (col in 0 until size) {
            checkGroup(IntArray(size) { it * size + col })
        }
        for (boxIndex in 0 until size) {
            val top = (boxIndex / box) * box
            val left = (boxIndex % box) * box
            checkGroup(
                IntArray(size) { (top + it / box) * size + left + it % box },
            )
        }
    }
}
