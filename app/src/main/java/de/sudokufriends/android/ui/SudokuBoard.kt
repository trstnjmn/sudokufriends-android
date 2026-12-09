package de.sudokufriends.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.sudokufriends.android.core.Puzzle
import de.sudokufriends.android.util.digitLabel
import kotlin.math.sqrt

@Composable
fun SudokuBoard(
    puzzle: Puzzle,
    values: IntArray,
    notes: List<Set<Int>>,
    givenMask: BooleanArray,
    selected: Int?,
    conflicts: Set<Int>,
    showMistakes: Boolean,
    highlightSame: Boolean,
    highlightPeers: Boolean,
    interactive: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = puzzle.size
    val boxRows = sqrt(size.toDouble()).toInt().coerceAtLeast(1)
    val boxCols = size / boxRows
    val cageInfo = remember(puzzle) {
        val index = IntArray(size * size) { -1 }
        val sums = IntArray(size * size) { -1 }
        puzzle.cages.forEachIndexed { cageIdx, cage ->
            cage.cells.forEach { cell ->
                if (cell in index.indices) {
                    index[cell] = cageIdx
                    sums[cell] = cage.sum
                }
            }
        }
        index to sums
    }
    val selectedValue = selected?.let { values[it] } ?: 0
    val colors = androidx.compose.material3.MaterialTheme.colorScheme
    val digitSize: TextUnit = if (size <= 9) 26.sp else 15.sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(colors.surfaceVariant)
            .padding(2.dp),
    ) {
        for (row in 0 until size) {
            Row(modifier = Modifier.weight(1f)) {
                for (col in 0 until size) {
                    val index = row * size + col
                    val given = givenMask[index]
                    val wrong = showMistakes && !given && values[index] != 0 &&
                        values[index] != puzzle.solution[index]
                    val isSelected = index == selected
                    val isPeer = highlightPeers && selected != null &&
                        (selected / size == row || selected % size == col ||
                            sameBox(selected, row, col, size, boxRows, boxCols))
                    val isSame = highlightSame && selectedValue != 0 && !isSelected &&
                        values[index] == selectedValue
                    val background = when {
                        isSelected -> colors.primaryContainer
                        wrong -> colors.errorContainer
                        conflictAt(conflicts, index, given) -> colors.errorContainer.copy(alpha = 0.45f)
                        isSame -> colors.secondaryContainer
                        isPeer -> colors.surfaceVariant
                        given -> colors.surface
                        else -> colors.surface
                    }
                    val foreground = when {
                        wrong -> colors.onErrorContainer
                        given -> colors.onSurface
                        else -> colors.primary
                    }
                    val borderColor = colors.outline
                    val cageColor = colors.tertiary

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(background)
                            .drawBehind {
                                drawGridLines(
                                    row = row,
                                    col = col,
                                    boardSize = size,
                                    boxRows = boxRows,
                                    boxCols = boxCols,
                                    color = borderColor,
                                )
                                if (puzzle.cages.isNotEmpty()) {
                                    drawCageLines(
                                        row = row,
                                        col = col,
                                        boardSize = size,
                                        cageIndex = cageInfo.first[index],
                                        cageIndexes = cageInfo.first,
                                        color = cageColor,
                                    )
                                }
                            }
                            .then(if (interactive) Modifier.clickable { onSelect(index) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (puzzle.cages.isNotEmpty() && cageInfo.second[index] >= 0 &&
                            isCageStart(row, col, size, cageInfo.first)
                        ) {
                            Text(
                                text = cageInfo.second[index].toString(),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = colors.tertiary,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(1.dp),
                            )
                        }
                        val value = values[index]
                        if (value != 0) {
                            Text(
                                text = digitLabel(value, size),
                                fontSize = digitSize,
                                fontWeight = if (given) FontWeight.Bold else FontWeight.Medium,
                                color = foreground,
                            )
                        } else if (notes.getOrNull(index)?.isNotEmpty() == true) {
                            NotesGrid(notes = notes[index], size = size, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun conflictAt(conflicts: Set<Int>, index: Int, given: Boolean): Boolean =
    !given && index in conflicts

private fun sameBox(
    selected: Int,
    row: Int,
    col: Int,
    size: Int,
    boxRows: Int,
    boxCols: Int,
): Boolean {
    val boxHeight = size / boxRows
    val boxWidth = size / boxCols
    return selected / size / boxHeight == row / boxHeight &&
        selected % size / boxWidth == col / boxWidth
}

private fun neighborIndex(row: Int, col: Int, dr: Int, dc: Int, size: Int): Int? {
    val r = row + dr
    val c = col + dc
    return if (r in 0 until size && c in 0 until size) r * size + c else null
}

private fun isCageStart(row: Int, col: Int, size: Int, cageIndexes: IntArray): Boolean {
    val index = row * size + col
    val current = cageIndexes[index]
    if (current < 0) return false
    val top = neighborIndex(row, col, -1, 0, size)
    val left = neighborIndex(row, col, 0, -1, size)
    return (top == null || cageIndexes[top] != current) ||
        (left == null || cageIndexes[left] != current)
}

private fun DrawScope.drawGridLines(
    row: Int,
    col: Int,
    boardSize: Int,
    boxRows: Int,
    boxCols: Int,
    color: Color,
) {
    val thin = 1.dp.toPx()
    val thick = 2.dp.toPx()
    val boxHeight = boardSize / boxRows
    val boxWidth = boardSize / boxCols
    val topWidth = if (row % boxHeight == 0) thick else thin
    val leftWidth = if (col % boxWidth == 0) thick else thin
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), topWidth)
    drawLine(color, Offset(0f, 0f), Offset(0f, size.height), leftWidth)
    if (row == boardSize - 1) {
        drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), thick)
    }
    if (col == boardSize - 1) {
        drawLine(color, Offset(size.width, 0f), Offset(size.width, size.height), thick)
    }
}

private fun DrawScope.drawCageLines(
    row: Int,
    col: Int,
    boardSize: Int,
    cageIndex: Int,
    cageIndexes: IntArray,
    color: Color,
) {
    if (cageIndex < 0) return
    val stroke = 2.dp.toPx()
    fun different(r: Int, c: Int): Boolean {
        if (r !in 0 until boardSize || c !in 0 until boardSize) return true
        return cageIndexes[r * boardSize + c] != cageIndex
    }
    if (different(row - 1, col)) {
        drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), stroke)
    }
    if (different(row, col - 1)) {
        drawLine(color, Offset(0f, 0f), Offset(0f, size.height), stroke)
    }
    if (different(row + 1, col)) {
        drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), stroke)
    }
    if (different(row, col + 1)) {
        drawLine(color, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
    }
}

@Composable
private fun NotesGrid(notes: Set<Int>, size: Int, color: Color) {
    val side = sqrt(size.toDouble()).toInt().coerceAtLeast(1)
    val fontSize: TextUnit = if (size <= 9) 8.sp else 6.sp
    Column(modifier = Modifier.fillMaxHeight(0.98f)) {
        for (r in 0 until side) {
            Row(modifier = Modifier.weight(1f)) {
                for (c in 0 until side) {
                    val value = r * side + c + 1
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value in notes) {
                            Text(
                                text = digitLabel(value, size),
                                fontSize = fontSize,
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }
}
