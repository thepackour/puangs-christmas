package com.puang.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.puang.app.R

/** Size of field_login.png, the input box from the login mockup. */
const val FIELD_WIDTH = 607f
const val FIELD_HEIGHT = 111f

/** Gray-purple of the "ID" / "Password" placeholders in the mockup. */
val PlaceholderColor = Color(0xFFA4A3C5)

/** Inside and frame colors of the login mockup's panel. */
val FormPanelColor = Color(0xFF26234F)
val FormPanelBorder = Color(0xFFD2D0E5)

/**
 * The mockup's light input box with a text field on it, top left at ([x], [y]) in mockup pixels.
 * The placeholder shows in the box while it is empty, like "ID" and "Password" in the mockup.
 */
@Composable
fun DesignScope.DesignTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    x: Float,
    y: Float,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    DesignImage(R.drawable.field_login, x, y)
    val style = TextStyle(
        fontFamily = ButtonFont,
        fontWeight = FontWeight.Normal,
        fontSize = textSize(44f),
        color = if (isError) ErrorRed else Navy,
        textAlign = TextAlign.Center,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Navy),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        // Keep the text off the rounded ends of the box.
        modifier = Modifier.place(x + 40f, y, FIELD_WIDTH - 80f, FIELD_HEIGHT),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = PlaceholderColor))
                inner()
            }
        },
    )
}

/** A line of text placed by mockup pixels and centered in its box. */
@Composable
fun DesignScope.DesignText(
    text: String,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    size: Float,
    color: Color = Color.White,
    align: TextAlign = TextAlign.Center,
    fontFamily: FontFamily = ButtonFont,
) {
    // Built out here: inside Box's content, DesignScope members such as textSize() can't be
    // called implicitly (BoxScope's DSL marker hides the outer DesignScope receiver).
    val style = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = textSize(size),
        color = color,
        textAlign = align,
    )
    Box(
        contentAlignment = when (align) {
            TextAlign.Start, TextAlign.Left -> Alignment.CenterStart
            TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
            else -> Alignment.Center
        },
        modifier = Modifier.place(x, y, w, h),
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = style,
        )
    }
}

/** Dark panel with a light frame, like the login mockup's panel, for forms that have no panel in their background. */
@Composable
fun DesignScope.DesignPanel(x: Float, y: Float, w: Float, h: Float) {
    val shape = CutCornerShape(px(28f))
    Box(
        modifier = Modifier
            .place(x, y, w, h)
            .background(FormPanelColor.copy(alpha = 0.97f), shape)
            .border(px(8f), FormPanelBorder, shape),
    )
}
