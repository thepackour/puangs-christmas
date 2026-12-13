package com.puang.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.puang.app.R

/**
 * Pixel font close to the mockups (Pixelify Sans, SIL Open Font License).
 * Swap the files in res/font if the designer picks another font.
 */
val PixelFont = FontFamily(
    Font(R.font.pixelify_sans_regular, FontWeight.Normal),
    Font(R.font.pixelify_sans_bold, FontWeight.Bold),
)

/**
 * Font for button labels: DungGeunMo + Fixedsys by CACTUS (public domain, free for commercial use).
 * https://cactus.tistory.com/193 . res/font/dunggeunmo.ttf keeps only Latin letters, digits and
 * punctuation to keep the app small, since all in-app text is English.
 * It has a single weight, so use FontWeight.Normal (bold would be faked and blur the pixels).
 */
val ButtonFont = FontFamily(
    Font(R.font.dunggeunmo, FontWeight.Normal),
)

/** Material's default sizes, all in the pixel font. labelLarge is what Material buttons use. */
val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = PixelFont),
        displayMedium = displayMedium.copy(fontFamily = PixelFont),
        displaySmall = displaySmall.copy(fontFamily = PixelFont),
        headlineLarge = headlineLarge.copy(fontFamily = PixelFont),
        headlineMedium = headlineMedium.copy(fontFamily = PixelFont),
        headlineSmall = headlineSmall.copy(fontFamily = PixelFont),
        titleLarge = titleLarge.copy(fontFamily = PixelFont),
        titleMedium = titleMedium.copy(fontFamily = PixelFont),
        titleSmall = titleSmall.copy(fontFamily = PixelFont),
        bodyLarge = bodyLarge.copy(fontFamily = PixelFont),
        bodyMedium = bodyMedium.copy(fontFamily = PixelFont),
        bodySmall = bodySmall.copy(fontFamily = PixelFont),
        labelLarge = labelLarge.copy(fontFamily = ButtonFont, fontWeight = FontWeight.Normal),
        labelMedium = labelMedium.copy(fontFamily = PixelFont),
        labelSmall = labelSmall.copy(fontFamily = PixelFont),
    )
}
