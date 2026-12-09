package de.sudokufriends.android.core

import kotlin.math.sqrt

/**
 * Backtracking solver using bit masks for rows, columns and boxes.
 * The next cell is chosen with the minimum remaining values (MRV) heuristic.
 * Killer cages add a distinctness and a sum constraint with remaining-sum pruning.
 */
object PuzzleSolver {

    /** Returns the number of solutions, capped at [limit]. Invalid puzzles have zero solutions. */
    fun countSolutions(
        givens: IntArray,
        size: Int,
        cages: List<Cage> = emptyList(),
        limit: Int = 2,
    ): Int {
        if (limit <= 0 || !validInput(givens, size, cages)) return 0
        val search = Search(size, givens, cages, Long.MAX_VALUE)
        if (!search.valid) return 0
        return search.count(limit)
    }

    /** First valid solution, or null if the puzzle is invalid or has no solution. */
    fun solve(givens: IntArray, size: Int, cages: List<Cage> = emptyList()): IntArray? {
        if (!validInput(givens, size, cages)) return null
        val search = Search(size, givens, cages, Long.MAX_VALUE)
        if (!search.valid) return null
        return search.solveFirst()
    }

    /**
     * Like [countSolutions], but stops at [deadlineNanos] (System.nanoTime() basis).
     * Returns -1 when the search was cut short, so callers can distinguish
     * "unknown" from a genuine solution count.
     */
    internal fun countSolutionsWithDeadline(
        givens: IntArray,
        size: Int,
        cages: List<Cage>,
        limit: Int,
        deadlineNanos: Long,
    ): Int {
        if (limit <= 0 || !validInput(givens, size, cages)) return 0
        val search = Search(size, givens, cages, deadlineNanos)
        if (!search.valid) return 0
        val count = search.count(limit)
        return if (search.timedOut) -1 else count
    }

    private fun validInput(givens: IntArray, size: Int, cages: List<Cage>): Boolean {
        if (size <= 0 || size > 16) return false
        val box = sqrt(size.toDouble()).toInt()
        if (box * box != size) return false
        val cellCount = size * size
        if (givens.size != cellCount) return false
        if (givens.any { it < 0 || it > size }) return false

        val owner = IntArray(cellCount) { -1 }
        for ((index, cage) in cages.withIndex()) {
            if (cage.cells.isEmpty() || cage.cells.size > size) return false
            // Smallest / largest possible sum of k distinct values from 1..size.
            var minSum = 0
            var maxSum = 0
            for (k in 1..cage.cells.size) {
                minSum += k
                maxSum += size - k + 1
            }
            if (cage.sum < minSum || cage.sum > maxSum) return false
            val seen = BooleanArray(cellCount)
            for (cell in cage.cells) {
                if (cell < 0 || cell >= cellCount || owner[cell] != -1 || seen[cell]) return false
                seen[cell] = true
                owner[cell] = index
            }
        }
        return true
    }

    private class Search(
        private val size: Int,
        givens: IntArray,
        cages: List<Cage>,
        private val deadlineNanos: Long,
    ) {
        private val cellCount = size * size
        private val boxSize = sqrt(size.toDouble()).toInt()
        private val fullMask = (1L shl size) - 1L

        private val values = IntArray(cellCount)
        private val rowMask = LongArray(size)
        private val colMask = LongArray(size)
        private val boxMask = LongArray(size)

        private val cageOfCell = IntArray(cellCount) { -1 }
        private val cageCells = Array(cages.size) { cages[it].cells.toIntArray() }
        private val cageMask = LongArray(cages.size)
        private val cageRemaining = IntArray(cages.size) { cages[it].sum }
        private val cageAssigned = IntArray(cages.size)

        var valid = true
            private set
        var timedOut = false
            private set

        private var nodes = 0L

        init {
            initialize(givens)
        }

        private fun initialize(givens: IntArray) {
            for (ci in cageCells.indices) {
                for (cell in cageCells[ci]) cageOfCell[cell] = ci
            }

            givens.copyInto(values)
            for (idx in 0 until cellCount) {
                val v = values[idx]
                if (v == 0) continue
                val r = idx / size
                val c = idx - r * size
                val b = (r / boxSize) * boxSize + c / boxSize
                val bit = 1L shl (v - 1)
                val cg = cageOfCell[idx]
                if ((rowMask[r] and bit) != 0L ||
                    (colMask[c] and bit) != 0L ||
                    (boxMask[b] and bit) != 0L ||
                    (cg >= 0 && (cageMask[cg] and bit) != 0L)
                ) {
                    valid = false
                    return
                }
                rowMask[r] = rowMask[r] or bit
                colMask[c] = colMask[c] or bit
                boxMask[b] = boxMask[b] or bit
                if (cg >= 0) {
                    cageMask[cg] = cageMask[cg] or bit
                    cageAssigned[cg] += 1
                    cageRemaining[cg] -= v
                }
            }
            for (ci in cageCells.indices) {
                if (cageAssigned[ci] == cageCells[ci].size && cageRemaining[ci] != 0) {
                    valid = false
                    return
                }
            }
        }

        fun count(limit: Int): Int = dfs(limit, null)

        fun solveFirst(): IntArray? {
            val out = IntArray(cellCount)
            return if (dfs(1, out) == 1 && !timedOut) out else null
        }

        private fun dfs(limit: Int, out: IntArray?): Int {
            if (timedOut) return 0
            nodes++
            if (deadlineNanos != Long.MAX_VALUE &&
                (nodes and 255L) == 0L &&
                System.nanoTime() > deadlineNanos
            ) {
                timedOut = true
                return 0
            }

            var bestIdx = -1
            var bestMask = 0L
            var bestCount = Int.MAX_VALUE
            for (idx in 0 until cellCount) {
                if (values[idx] != 0) continue
                val mask = candidates(idx)
                if (mask == 0L) return 0
                val count = mask.countOneBits()
                if (count < bestCount) {
                    bestCount = count
                    bestIdx = idx
                    bestMask = mask
                    if (count == 1) break
                }
            }

            if (bestIdx < 0) {
                if (!cagesSatisfied()) return 0
                if (out != null) values.copyInto(out)
                return 1
            }

            var total = 0
            var mask = bestMask
            while (mask != 0L) {
                val bit = mask and -mask
                mask -= bit
                val v = java.lang.Long.numberOfTrailingZeros(bit) + 1
                val cg = cageOfCell[bestIdx]
                if (cg >= 0 && !cageAllows(cg, v)) continue
                place(bestIdx, v)
                total += dfs(limit - total, out)
                unplace(bestIdx, v)
                if (timedOut || total >= limit) break
            }
            return total
        }

        private fun candidates(idx: Int): Long {
            val r = idx / size
            val c = idx - r * size
            val b = (r / boxSize) * boxSize + c / boxSize
            var mask = fullMask and rowMask[r].inv() and colMask[c].inv() and boxMask[b].inv()
            val cg = cageOfCell[idx]
            if (cg >= 0) {
                mask = mask and cageMask[cg].inv()
                // Last empty cell of a cage: it must take exactly the remaining sum.
                if (cageAssigned[cg] == cageCells[cg].size - 1) {
                    val need = cageRemaining[cg]
                    mask = if (need in 1..size) mask and (1L shl (need - 1)) else 0L
                }
            }
            return mask
        }

        /** Prunes values that cannot fit the remaining cage sum with distinct values. */
        private fun cageAllows(cg: Int, v: Int): Boolean {
            val rest = cageRemaining[cg] - v
            if (rest < 0) return false
            val left = cageCells[cg].size - cageAssigned[cg] - 1
            if (left == 0) return rest == 0

            val available = fullMask and cageMask[cg].inv() and (1L shl (v - 1)).inv()
            if (available.countOneBits() < left) return false

            var minSum = 0
            var taken = 0
            for (value in 1..size) {
                if ((available and (1L shl (value - 1))) != 0L && taken < left) {
                    minSum += value
                    taken++
                }
            }
            var maxSum = 0
            taken = 0
            for (value in size downTo 1) {
                if ((available and (1L shl (value - 1))) != 0L && taken < left) {
                    maxSum += value
                    taken++
                }
            }
            return rest in minSum..maxSum
        }

        private fun cagesSatisfied(): Boolean {
            for (ci in cageCells.indices) {
                if (cageRemaining[ci] != 0) return false
            }
            return true
        }

        private fun place(idx: Int, v: Int) {
            values[idx] = v
            val bit = 1L shl (v - 1)
            val r = idx / size
            val c = idx - r * size
            val b = (r / boxSize) * boxSize + c / boxSize
            rowMask[r] = rowMask[r] or bit
            colMask[c] = colMask[c] or bit
            boxMask[b] = boxMask[b] or bit
            val cg = cageOfCell[idx]
            if (cg >= 0) {
                cageMask[cg] = cageMask[cg] or bit
                cageAssigned[cg] += 1
                cageRemaining[cg] -= v
            }
        }

        private fun unplace(idx: Int, v: Int) {
            values[idx] = 0
            val bit = 1L shl (v - 1)
            val r = idx / size
            val c = idx - r * size
            val b = (r / boxSize) * boxSize + c / boxSize
            rowMask[r] = rowMask[r] xor bit
            colMask[c] = colMask[c] xor bit
            boxMask[b] = boxMask[b] xor bit
            val cg = cageOfCell[idx]
            if (cg >= 0) {
                cageMask[cg] = cageMask[cg] xor bit
                cageAssigned[cg] -= 1
                cageRemaining[cg] += v
            }
        }
    }
}
