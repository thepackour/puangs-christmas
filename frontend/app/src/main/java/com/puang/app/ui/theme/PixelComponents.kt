package com.puang.app.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Shared pieces in the style of the designer's mockups.
 * When the real button/panel images arrive, swap the drawing inside these composables;
 * the screens only call them.
 */

/** Night-sky gradient behind the menu screens. White text by default. */
@Composable
fun NightBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NightTop, NightMid, NightLow, NightBottom))),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            content()
        }
    }
}

enum class PixelButtonStyle { Yellow, Lavender }

/**
 * Big chunky button like "Create Room" (yellow) and "Join Room" (lavender) on the main screen.
 * Shows a spinner instead of the text while [loading].
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Yellow,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 56.dp,
    fontSizeSp: Int = 24,
) {
    val (top, bottom, textColor) = when (style) {
        PixelButtonStyle.Yellow -> Triple(ButtonYellowTop, ButtonYellowBottom, ButtonYellowText)
        PixelButtonStyle.Lavender -> Triple(ButtonLavenderTop, ButtonLavenderBottom, ButtonLavenderText)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.55f)
            // Pressed buttons sink a little, like the mockup's chunky buttons.
            .offset(y = if (pressed) 2.dp else 0.dp)
            .background(Brush.verticalGradient(listOf(top, bottom)), shape)
            .border(3.dp, Color.White.copy(alpha = 0.9f), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = textColor, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text = text,
                color = textColor,
                style = TextStyle(
                    fontFamily = ButtonFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = fontSizeSp.sp,
                    shadow = Shadow(color = Color.White, offset = Offset(2f, 2f)),
                ),
            )
        }
    }
}

/** Light panel with a navy outline, for forms and cards on the night background. Navy text inside. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .background(PanelLight.copy(alpha = 0.96f), shape)
            .border(3.dp, Navy.copy(alpha = 0.85f), shape)
            .padding(16.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Navy) {
            content()
        }
    }
}

/** A pixel-art image from res/drawable-nodpi, drawn without smoothing so the pixels stay sharp. */
@Composable
fun PixelImage(resId: Int, contentDescription: String?, modifier: Modifier = Modifier) {
    Image(
        bitmap = ImageBitmap.imageResource(resId),
        contentDescription = contentDescription,
        modifier = modifier,
        filterQuality = FilterQuality.None,
    )
}
