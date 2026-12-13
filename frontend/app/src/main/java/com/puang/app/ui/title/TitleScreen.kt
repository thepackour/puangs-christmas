package com.puang.app.ui.title

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.puang.app.R
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.DesignButton
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW

/** First screen: the title art (main_com.png in the mockups) with a "start" button. */
@Composable
fun TitleScreen(onStartClick: () -> Unit, modifier: Modifier = Modifier) {
    DesignScreen(background = R.drawable.bg_title, modifier = modifier) {
        DesignButton(R.drawable.btn_start, x = 875f, y = 954f, contentDescription = "Start", onClick = onStartClick)
    }
}

@Preview(device = LANDSCAPE_PREVIEW)
@Composable
private fun TitleScreenPreview() {
    AppTheme { TitleScreen(onStartClick = {}) }
}
