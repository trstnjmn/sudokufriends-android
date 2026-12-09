package de.sudokufriends.android.core

enum class Variant { CLASSIC, BIG, KILLER }

enum class Difficulty(val label: String) {
    EASY("Einfach"),
    MEDIUM("Mittel"),
    ADVANCED("Fortgeschritten"),
    HARD("Schwer"),
    EXPERT("Experte"),
    INSANE("Extrem");

    companion object {
        fun forVariant(v: Variant): List<Difficulty> = when (v) {
            Variant.CLASSIC -> listOf(EASY, MEDIUM, ADVANCED, HARD, EXPERT, INSANE)
            Variant.BIG -> listOf(EASY, MEDIUM, HARD, EXPERT)
            Variant.KILLER -> listOf(EASY, MEDIUM, ADVANCED, HARD)
        }
    }
}

/** A killer cage. [cells] are indices row * size + col. */
data class Cage(val cells: List<Int>, val sum: Int)

data class Puzzle(
    val variant: Variant,
    val difficulty: Difficulty,
    val size: Int,
    val givens: IntArray,
    val solution: IntArray,
    val cages: List<Cage> = emptyList(),
)

enum class MoveResult { CORRECT, WRONG, COMPLETE, INVALID }

/** A move on the board. value 0 means clearing the cell. */
data class Move(val index: Int, val value: Int)
