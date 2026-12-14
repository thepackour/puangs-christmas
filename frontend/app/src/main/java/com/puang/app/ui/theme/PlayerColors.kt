package com.puang.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One color per player, picked by the server's colorIndex (0-3, max 4 players).
 * Bow colors of the designer's character_1..4 sprites, in the same order.
 */
val PlayerColors = listOf(
    Color(0xFFE94641), // red
    Color(0xFFFFBB64), // yellow
    Color(0xFF64CD65), // green
    Color(0xFF58A2F4), // blue
)

fun playerColor(colorIndex: Int): Color = PlayerColors[colorIndex.mod(PlayerColors.size)]
