package de.sudokufriends.android.core

import java.util.Random
import kotlin.math.sqrt

/** Creates complete solutions and removes cells while a uniqueness check allows it. */
object PuzzleGenerator {

    private const val CLASSIC_BUDGET_NANOS = 8_000_000_000L
    private const val BIG_BUDGET_NANOS = 4_000_000_000L
    private const val KILLER_BUDGET_NANOS = 4_000_000_000L

    fun generate(variant: Variant, difficulty: Difficulty): Puzzle {
        val allowed = Difficulty.forVariant(variant)
        val effective = if (difficulty in allowed) difficulty else allowed.last()
        return when (variant) {
            Variant.CLASSIC -> generateClassic(effective, difficulty)
            Variant.BIG -> generateBig(effective, difficulty)
            Variant.KILLER -> generateKiller(effective, difficulty)
        }
    }

    private fun generateClassic(effective: Difficulty, requested: Difficulty): Puzzle {
        val size = 9
        val random = Random()
        val target = classicTarget(effective)
        val deadline = System.nanoTime() + CLASSIC_BUDGET_NANOS
        var bestSolution = randomSolution(size, random)
        var bestGivens = reduce(
            solution = bestSolution,
            size = size,
            cages = emptyList(),
            target = target,
            random = random,
            deadlineNanos = deadline,
            symmetric = true,
            killer = false,
        )
        // Several fresh attempts get closer to the (sometimes very low) target.
        var attempt = 0
        while (bestGivens.count { it != 0 } > target && attempt < 6 && System.nanoTime() < deadline) {
            attempt++
            val solution = randomSolution(size, random)
            val givens = reduce(
                solution = solution,
                size = size,
                cages = emptyList(),
                target = target,
                random = random,
                deadlineNanos = deadline,
                symmetric = true,
                killer = false,
            )
            if (givens.count { it != 0 } < bestGivens.count { it != 0 }) {
                bestSolution = solution
                bestGivens = givens
            }
        }
        return Puzzle(Variant.CLASSIC, requested, size, bestGivens, bestSolution)
    }

    private fun generateBig(effective: Difficulty, requested: Difficulty): Puzzle {
        val size = 16
        val random = Random()
        val solution = randomSolution(size, random)
        val deadline = System.nanoTime() + BIG_BUDGET_NANOS
        val givens = reduce(
            solution = solution,
            size = size,
            cages = emptyList(),
            target = bigTarget(effective),
            random = random,
            deadlineNanos = deadline,
            symmetric = true,
            killer = false,
        )
        return Puzzle(Variant.BIG, requested, size, givens, solution)
    }

    private fun generateKiller(effective: Difficulty, requested: Difficulty): Puzzle {
        val size = 9
        val random = Random()
        val solution = randomSolution(size, random)
        val cages = buildCages(solution, random)
        val deadline = System.nanoTime() + KILLER_BUDGET_NANOS
        val givens = reduce(
            solution = solution,
            size = size,
            cages = cages,
            target = killerTarget(effective),
            random = random,
            deadlineNanos = deadline,
            symmetric = false,
            killer = true,
        )
        return Puzzle(Variant.KILLER, requested, size, givens, solution, cages)
    }

    private fun classicTarget(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 42
        Difficulty.MEDIUM -> 36
        Difficulty.ADVANCED -> 32
        Difficulty.HARD -> 28
        Difficulty.EXPERT -> 25
        Difficulty.INSANE -> 22
    }

    private fun bigTarget(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 130
        Difficulty.MEDIUM -> 110
        Difficulty.HARD -> 95
        else -> 85
    }

    private fun killerTarget(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 30
        Difficulty.MEDIUM -> 25
        Difficulty.ADVANCED -> 20
        else -> 14
    }

    /** Randomized backtracking with MRV; falls back to a shuffled base pattern. */
    private fun randomSolution(size: Int, random: Random): IntArray {
        val cellCount = size * size
        val box = sqrt(size.toDouble()).toInt()
        val fullMask = (1L shl size) - 1L
        val values = IntArray(cellCount)
        val rowMask = LongArray(size)
        val colMask = LongArray(size)
        val boxMask = LongArray(size)
        val order = IntArray(cellCount) { it }
        for (i in cellCount - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = order[i]
            order[i] = order[j]
            order[j] = tmp
        }
        var nodes = 0

        fun place(idx: Int, v: Int) {
            values[idx] = v
            val bit = 1L shl (v - 1)
            val r = idx / size
            val c = idx - r * size
            val b = (r / box) * box + c / box
            rowMask[r] = rowMask[r] or bit
            colMask[c] = colMask[c] or bit
            boxMask[b] = boxMask[b] or bit
        }

        fun unplace(idx: Int, v: Int) {
            values[idx] = 0
            val bit = 1L shl (v - 1)
            val r = idx / size
            val c = idx - r * size
            val b = (r / box) * box + c / box
            rowMask[r] = rowMask[r] xor bit
            colMask[c] = colMask[c] xor bit
            boxMask[b] = boxMask[b] xor bit
        }

        fun dfs(): Boolean {
            if (nodes++ > 200_000) return false
            var bestIdx = -1
            var bestMask = 0L
            var bestCount = Int.MAX_VALUE
            for (idx in order) {
                if (values[idx] != 0) continue
                val r = idx / size
                val c = idx - r * size
                val b = (r / box) * box + c / box
                val mask = fullMask and rowMask[r].inv() and colMask[c].inv() and boxMask[b].inv()
                if (mask == 0L) return false
                val count = mask.countOneBits()
                if (count < bestCount) {
                    bestCount = count
                    bestIdx = idx
                    bestMask = mask
                    if (count == 1) break
                }
            }
            if (bestIdx < 0) return true

            val candidates = ArrayList<Int>(bestCount)
            var mask = bestMask
            while (mask != 0L) {
                val bit = mask and -mask
                mask -= bit
                candidates.add(java.lang.Long.numberOfTrailingZeros(bit) + 1)
            }
            candidates.shuffle(random)
            for (v in candidates) {
                place(bestIdx, v)
                if (dfs()) return true
                unplace(bestIdx, v)
            }
            return false
        }

        return if (dfs()) values else patternSolution(size, random)
    }

    /** Guaranteed-valid complete grid from the standard cyclic pattern with shuffled bands, stacks and digits. */
    private fun patternSolution(size: Int, random: Random): IntArray {
        val box = sqrt(size.toDouble()).toInt()
        val rowOrder = ArrayList<Int>(size)
        for (band in (0 until box).shuffled(random)) {
            for (row in (band * box until (band + 1) * box).shuffled(random)) rowOrder.add(row)
        }
        val colOrder = ArrayList<Int>(size)
        for (stack in (0 until box).shuffled(random)) {
            for (col in (stack * box until (stack + 1) * box).shuffled(random)) colOrder.add(col)
        }
        val digits = (1..size).shuffled(random)
        val transpose = random.nextBoolean()
        val result = IntArray(size * size)
        for (r in 0 until size) {
            for (c in 0 until size) {
                val rr = if (transpose) colOrder[c] else rowOrder[r]
                val cc = if (transpose) rowOrder[r] else colOrder[c]
                result[r * size + c] = digits[(rr * box + rr / box + cc) % size]
            }
        }
        return result
    }

    /**
     * Removes as many cells as possible while keeping exactly one solution.
     * With [symmetric], the cell opposite the centre is removed at the same time.
     * For killer puzzles every cage keeps at least one empty cell.
     */
    private fun reduce(
        solution: IntArray,
        size: Int,
        cages: List<Cage>,
        target: Int,
        random: Random,
        deadlineNanos: Long,
        symmetric: Boolean,
        killer: Boolean,
    ): IntArray {
        val cellCount = size * size
        val givens = solution.copyOf()
        var remaining = cellCount

        if (killer) {
            // A cage consisting entirely of givens is trivial: force one blank per cage.
            for (cage in cages) {
                var removed = false
                for (cell in cage.cells.shuffled(random)) {
                    if (givens[cell] == 0) {
                        removed = true
                        break
                    }
                    givens[cell] = 0
                    val check = PuzzleSolver.countSolutionsWithDeadline(
                        givens, size, cages, 2, deadlineNanos,
                    )
                    if (check == 1 || check < 0) {
                        if (check == 1) remaining--
                        removed = true
                        break
                    }
                    givens[cell] = solution[cell]
                }
                if (!removed) {
                    val cell = cage.cells[random.nextInt(cage.cells.size)]
                    givens[cell] = 0
                    remaining--
                }
            }
        }

        var passes = 0
        while (remaining > target && passes < 4) {
            passes++
            var progress = false
            val order = IntArray(cellCount) { it }
            for (i in cellCount - 1 downTo 1) {
                val j = random.nextInt(i + 1)
                val tmp = order[i]
                order[i] = order[j]
                order[j] = tmp
            }
            for (idx in order) {
                if (System.nanoTime() > deadlineNanos || remaining <= target) return givens
                if (givens[idx] == 0) continue

                val mirror = cellCount - 1 - idx
                val pair = symmetric && mirror != idx && givens[mirror] != 0
                givens[idx] = 0
                if (pair) givens[mirror] = 0

                val check = PuzzleSolver.countSolutionsWithDeadline(
                    givens, size, cages, 2, deadlineNanos,
                )
                if (check == 1) {
                    remaining -= if (pair) 2 else 1
                    progress = true
                } else {
                    givens[idx] = solution[idx]
                    if (pair) givens[mirror] = solution[mirror]
                    if (check < 0) return givens
                }
            }
            if (!progress) break
        }
        return givens
    }

    private fun buildCages(solution: IntArray, random: Random): List<Cage> {
        val size = 9
        val cellCount = size * size
        val owner = IntArray(cellCount) { -1 }
        val cages = ArrayList<Cage>()
        val order = (0 until cellCount).toList().shuffled(random)
        for (start in order) {
            if (owner[start] != -1) continue
            val wanted = when (random.nextInt(10)) {
                0, 1 -> 1
                2, 3, 4, 5 -> 2
                6, 7, 8 -> 3
                else -> 4
            }
            val cells = ArrayList<Int>(wanted)
            val usedValues = HashSet<Int>()
            cells.add(start)
            usedValues.add(solution[start])
            while (cells.size < wanted) {
                val neighbours = ArrayList<Int>()
                for (cell in cells) {
                    val r = cell / size
                    val c = cell - r * size
                    val adjacent = listOf(
                        if (r > 0) cell - size else -1,
                        if (r < size - 1) cell + size else -1,
                        if (c > 0) cell - 1 else -1,
                        if (c < size - 1) cell + 1 else -1,
                    )
                    for (candidate in adjacent) {
                        if (candidate >= 0 && owner[candidate] == -1 &&
                            solution[candidate] !in usedValues && candidate !in neighbours
                        ) {
                            neighbours.add(candidate)
                        }
                    }
                }
                if (neighbours.isEmpty()) break
                val next = neighbours[random.nextInt(neighbours.size)]
                cells.add(next)
                usedValues.add(solution[next])
            }
            val cageIndex = cages.size
            for (cell in cells) owner[cell] = cageIndex
            cages.add(Cage(cells.toList(), cells.sumOf { solution[it] }))
        }
        return cages
    }
}
