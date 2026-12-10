package com.puang.app.ui.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

// Placeholder tile colors until the designer's map assets arrive.
private val EmptyColor = Color(0xFFEDE7D9)
private val WallColor = Color(0xFF2E7D32)
private val BreakableColor = Color(0xFF8D6E63)
private val GoalColor = Color(0xFFFFC107)
private val OtherColor = Color(0xFF9E9E9E)

/**
 * Small square drawing of a map: one colored cell per tile.
 * [tiles] is tiles[y][x] with the server's byte values (upper 4 bits = type).
 */
@Composable
fun MapPreview(tiles: List<List<Int>>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.aspectRatio(1f)) {
        val rows = tiles.size
        if (rows == 0) {
            drawRect(EmptyColor)
            return@Canvas
        }
        val cell = size.width / rows
        tiles.forEachIndexed { y, row ->
            row.forEachIndexed { x, value ->
                drawRect(
                    color = tileColor(value),
                    topLeft = Offset(x * cell, y * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}

private fun tileColor(value: Int): Color = when ((value shr 4) and 0x0F) {
    0 -> EmptyColor
    1 -> WallColor
    2 -> BreakableColor
    4 -> GoalColor
    else -> OtherColor
}
