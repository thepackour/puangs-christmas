package com.puang.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.puang.app.R
import com.puang.app.data.Direction
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The designer's Puang sprite sheets (res/drawable-nodpi/character_1..4.png, 576×1536 each:
 * the 144×384 originals scaled ×4 so they share the map assets' scale). One sheet per player slot;
 * they differ only in the bow's color. See [characterSheet].
 *
 * 3 columns × 4 rows of 192×384 frames. Rows: facing left, facing right, front (down), back (up).
 * Columns: step with one foot, standing, step with the other foot.
 * The character only fills the lower part of each frame, so frames are cut to [FRAME_TOP]..384.
 */
object PuangSheet {
    const val FRAME_WIDTH = 192
    private const val ROW_HEIGHT = 384

    /** First row of the frame that has pixels in it; the rest above is empty. */
    private const val FRAME_TOP = 160
    const val FRAME_HEIGHT = ROW_HEIGHT - FRAME_TOP

    /** Column of the standing pose. */
    const val STANDING = 1

    /** Frame order while walking. */
    val WALK_CYCLE = intArrayOf(0, 1, 2, 1)

    /**
     * Middle of the hood in each frame, in frame pixels (measured from the image).
     * Drawing each frame around this point keeps the head still while the body sways.
     */
    private val CENTER_X = arrayOf(
        floatArrayOf(92f, 96f, 96f), // left
        floatArrayOf(96f, 96f, 100f), // right
        floatArrayOf(98f, 98f, 98f), // front
        floatArrayOf(98f, 98f, 98f), // back
    )

    fun row(facing: Direction): Int = when (facing) {
        Direction.LEFT -> 0
        Direction.RIGHT -> 1
        Direction.DOWN -> 2
        Direction.UP -> 3
    }

    fun srcOffset(facing: Direction, column: Int) =
        IntOffset(column * FRAME_WIDTH, row(facing) * ROW_HEIGHT + FRAME_TOP)

    val srcSize = IntSize(FRAME_WIDTH, FRAME_HEIGHT)

    fun centerX(facing: Direction, column: Int): Float = CENTER_X[row(facing)][column]
}

/**
 * Draws one Puang frame with its hood centered on [centerX] and its feet on [feetY].
 * [scale] is screen pixels per sheet pixel.
 */
fun DrawScope.drawPuang(
    sheet: ImageBitmap,
    facing: Direction,
    column: Int,
    centerX: Float,
    feetY: Float,
    scale: Float,
    alpha: Float = 1f,
) {
    val left = centerX - PuangSheet.centerX(facing, column) * scale
    val top = feetY - PuangSheet.FRAME_HEIGHT * scale
    val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
    val dstSize = IntSize(
        (left + PuangSheet.FRAME_WIDTH * scale).roundToInt() - dstOffset.x,
        (top + PuangSheet.FRAME_HEIGHT * scale).roundToInt() - dstOffset.y,
    )
    drawImage(
        image = sheet,
        srcOffset = PuangSheet.srcOffset(facing, column),
        srcSize = PuangSheet.srcSize,
        dstOffset = dstOffset,
        dstSize = dstSize,
        alpha = alpha,
        filterQuality = FilterQuality.None,
    )
}

/** Sheets by colorIndex (0-3): red, yellow, green and blue bow, matching [PlayerColors]. */
private val CHARACTER_SHEETS = intArrayOf(
    R.drawable.character_1,
    R.drawable.character_2,
    R.drawable.character_3,
    R.drawable.character_4,
)

/** Drawable of the sprite sheet for the player in slot [colorIndex]. */
fun characterSheet(colorIndex: Int): Int = CHARACTER_SHEETS[colorIndex.mod(CHARACTER_SHEETS.size)]

/** The player's Puang standing and facing front, fitted inside its box (for avatars outside the game map). */
@Composable
fun PuangAvatar(colorIndex: Int, modifier: Modifier = Modifier) {
    val sheet = ImageBitmap.imageResource(characterSheet(colorIndex))
    Canvas(modifier = modifier) {
        val scale = min(size.width / PuangSheet.FRAME_WIDTH, size.height / PuangSheet.FRAME_HEIGHT)
        val feetY = size.height / 2f + PuangSheet.FRAME_HEIGHT * scale / 2f
        drawPuang(sheet, Direction.DOWN, PuangSheet.STANDING, size.width / 2f, feetY, scale)
    }
}
