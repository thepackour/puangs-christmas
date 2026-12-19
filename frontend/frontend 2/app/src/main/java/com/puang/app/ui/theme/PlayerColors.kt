package com.puang.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One color per player, picked by the server's colorIndex (0-3, max 4 players).
 * Placeholder values: replace with the designer's palette when the assets arrive.
 */
val PlayerColors = listOf(
    Color(0xFFE53935), // red
    Color(0xFF1E88E5), // blue
    Color(0xFF43A047), // green
    Color(0xFFFDD835), // yellow
)

fun playerColor(colorIndex: Int): Color = PlayerColors[colorIndex.mod(PlayerColors.size)]
