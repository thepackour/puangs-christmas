package com.puang.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

/** Size of the designer's mockups (*_com.png), in mockup pixels. Screen images are made for this size. */
const val DESIGN_WIDTH = 1920f
const val DESIGN_HEIGHT = 1080f

/**
 * Lets a screen place things at the mockup's pixel coordinates.
 * [scale] is dp per mockup pixel: the 1920×1080 stage is fitted to the screen.
 */
class DesignScope internal constructor(
    private val boxScope: BoxScope,
    val scale: Float,
    private val density: Density,
) : BoxScope by boxScope {

    /** A mockup length in dp. */
    fun px(value: Float): Dp = (value * scale).dp

    /** A text size given as a height in mockup pixels. */
    fun textSize(value: Float): TextUnit = with(density) { (value * scale).dp.toSp() }

    /** Puts the element at ([x], [y]) with size [w]×[h], all in mockup pixels. */
    fun Modifier.place(x: Float, y: Float, w: Float, h: Float): Modifier =
        this.offset(px(x), px(y)).size(px(w), px(h))
}

/**
 * A screen drawn like the mockups: [background] (a 1920×1080 image) fitted to the screen, with the
 * content placed on it by mockup coordinates. A screen wider than 16:9 (most phones) gets the
 * background's left and right edge columns stretched to fill the sides, so there are no black bars.
 *
 * While the keyboard is open, the whole stage moves up just enough to keep the mockup row
 * [keepAboveKeyboard] (a y in mockup pixels, e.g. the bottom of the last text field) visible.
 */
@Composable
fun DesignScreen(
    background: Int,
    modifier: Modifier = Modifier,
    keepAboveKeyboard: Float? = null,
    content: @Composable DesignScope.() -> Unit,
) {
    val image = ImageBitmap.imageResource(background)
    val density = LocalDensity.current
    val keyboard = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val scale = min(maxWidth.value / DESIGN_WIDTH, maxHeight.value / DESIGN_HEIGHT)
        val stageWidth = (DESIGN_WIDTH * scale).dp
        val stageHeight = (DESIGN_HEIGHT * scale).dp
        val shiftUp = if (keepAboveKeyboard == null || keyboard <= 0.dp) {
            0.dp
        } else {
            val stageTop = (maxHeight - stageHeight) / 2
            val bottom = stageTop + (keepAboveKeyboard * scale).dp
            (bottom - (maxHeight - keyboard - 8.dp)).coerceAtLeast(0.dp)
        }

        Canvas(modifier = Modifier.fillMaxSize()) { drawStretchedEdges(image) }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = -shiftUp)
                .size(stageWidth, stageHeight),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawImage(
                    image = image,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )
            }
            val scope = remember(this, scale, density) { DesignScope(this, scale, density) }
            scope.content()
        }
    }
}

/** Fills the space beside (or above and below) the centered stage with the image's edge pixels. */
private fun DrawScope.drawStretchedEdges(image: ImageBitmap) {
    val scale = min(size.width / image.width, size.height / image.height)
    val stageW = image.width * scale
    val stageH = image.height * scale
    val left = ((size.width - stageW) / 2f).roundToInt()
    val top = ((size.height - stageH) / 2f).roundToInt()
    val w = stageW.roundToInt()
    val h = stageH.roundToInt()
    if (left > 0) {
        drawImage(image, IntOffset(0, 0), IntSize(1, image.height), IntOffset(0, top), IntSize(left + 1, h))
        drawImage(
            image, IntOffset(image.width - 1, 0), IntSize(1, image.height),
            IntOffset(left + w - 1, top), IntSize(size.width.roundToInt() - left - w + 1, h),
        )
    }
    if (top > 0) {
        drawImage(image, IntOffset(0, 0), IntSize(image.width, 1), IntOffset(left, 0), IntSize(w, top + 1))
        drawImage(
            image, IntOffset(0, image.height - 1), IntSize(image.width, 1),
            IntOffset(left, top + h - 1), IntSize(w, size.height.roundToInt() - top - h + 1),
        )
    }
}

/**
 * One of the designer's images at its own size (1 image pixel = 1 mockup pixel), with its top left
 * corner at ([x], [y]) in mockup pixels.
 */
@Composable
fun DesignScope.DesignImage(
    resId: Int,
    x: Float,
    y: Float,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    val bitmap = ImageBitmap.imageResource(resId)
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        filterQuality = FilterQuality.Low,
        // Place first, so a click or alpha in [modifier] covers the image where it is drawn.
        modifier = Modifier.place(x, y, bitmap.width.toFloat(), bitmap.height.toFloat()).then(modifier),
    )
}

/**
 * A designer's button image at ([x], [y]). It sinks a little while pressed and is faded when disabled.
 */
@Composable
fun DesignScope.DesignButton(
    resId: Int,
    x: Float,
    y: Float,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    DesignImage(
        resId = resId,
        x = x,
        y = y + if (pressed) 6f else 0f,
        contentDescription = contentDescription,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    )
}
