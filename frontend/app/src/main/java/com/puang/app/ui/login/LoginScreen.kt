package com.puang.app.ui.login

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.DesignButton
import com.puang.app.ui.theme.DesignImage
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.DesignText
import com.puang.app.ui.theme.DesignTextField
import com.puang.app.ui.theme.ErrorRed
import com.puang.app.ui.theme.FIELD_HEIGHT
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW

/** Mockup positions (login_com.png), in mockup pixels. */
private const val FIELD_X = 657f
private const val EMAIL_Y = 270f
private const val PASSWORD_Y = 402f

/**
 * Stateless login UI, laid out like the login mockup: the "Login" panel (part of the background)
 * with the email and password boxes, "sign in", and "Don't have an account? sign up" below.
 * The mockup says "ID"; the server logs in with an email, so the first box says "Email".
 */
@Composable
fun LoginScreen(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DesignScreen(
        background = R.drawable.bg_login,
        modifier = modifier,
        keepAboveKeyboard = PASSWORD_Y + FIELD_HEIGHT,
    ) {
        DesignTextField(
            value = state.email,
            onValueChange = onEmailChange,
            placeholder = "Email",
            x = FIELD_X,
            y = EMAIL_Y,
            keyboardType = KeyboardType.Email,
        )
        DesignTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            placeholder = "Password",
            x = FIELD_X,
            y = PASSWORD_Y,
            keyboardType = KeyboardType.Password,
            isPassword = true,
            imeAction = ImeAction.Done,
            onDone = { if (state.canSubmit) onLoginClick() },
        )

        DesignButton(
            R.drawable.btn_sign_in, x = 812f, y = 546f,
            contentDescription = "Sign in",
            onClick = onLoginClick,
            enabled = state.canSubmit,
        )
        if (state.isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.place(1100f, 552f, 50f, 50f))
        }

        state.errorMessage?.let { message ->
            DesignText(message, x = 600f, y = 630f, w = 720f, h = 50f, size = 30f, color = ErrorRed)
        }

        DesignImage(R.drawable.txt_no_account, x = 727f, y = 782f, contentDescription = "Don't have an account?")
        DesignButton(R.drawable.btn_sign_up, x = 812f, y = 847f, contentDescription = "Sign up", onClick = onSignUpClick)
    }
}

@Preview(name = "Empty", device = LANDSCAPE_PREVIEW)
@Composable
private fun LoginScreenEmptyPreview() {
    AppTheme {
        LoginScreen(
            state = LoginUiState(),
            onEmailChange = {}, onPasswordChange = {}, onLoginClick = {}, onSignUpClick = {},
        )
    }
}

@Preview(name = "Error", device = LANDSCAPE_PREVIEW)
@Composable
private fun LoginScreenErrorPreview() {
    AppTheme {
        LoginScreen(
            state = LoginUiState(
                email = "test@puang.com",
                password = "12345",
                errorMessage = "Incorrect email or password.",
            ),
            onEmailChange = {}, onPasswordChange = {}, onLoginClick = {}, onSignUpClick = {},
        )
    }
}
