package de.sudokufriends.android.util

import de.sudokufriends.android.core.Variant

fun formatTime(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val hours = s / 3600
    val minutes = (s % 3600) / 60
    val seconds = s % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun digitLabel(value: Int, size: Int): String = when {
    value <= 0 -> ""
    value <= 9 -> value.toString()
    size <= 16 -> ('A'.code + value - 10).toChar().toString()
    else -> value.toString()
}

fun variantLabel(variant: Variant): String = when (variant) {
    Variant.CLASSIC -> "9×9 Sudoku"
    Variant.BIG -> "16×16 Sudoku"
    Variant.KILLER -> "Killer Sudoku"
}

fun variantShortLabel(variant: Variant): String = when (variant) {
    Variant.CLASSIC -> "9×9"
    Variant.BIG -> "16×16"
    Variant.KILLER -> "Killer"
}

fun isValidCageSum(cells: List<Int>, sum: Int, size: Int): Boolean =
    cells.isNotEmpty() && sum in cells.size..(cells.size * size)
