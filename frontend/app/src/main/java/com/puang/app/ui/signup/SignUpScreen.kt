package com.puang.app.ui.signup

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
import com.puang.app.ui.theme.DesignPanel
import com.puang.app.ui.theme.DesignScope
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.DesignText
import com.puang.app.ui.theme.DesignTextField
import com.puang.app.ui.theme.ErrorRed
import com.puang.app.ui.theme.FIELD_HEIGHT
import com.puang.app.ui.theme.FIELD_WIDTH
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW

/** Layout in mockup pixels. There is no sign-up mockup, so it follows the login one with 4 boxes in a 2×2 grid. */
private const val LEFT_X = 330f
private const val RIGHT_X = LEFT_X + FIELD_WIDTH + 46f
private const val TOP_Y = 260f
private const val BOTTOM_Y = 450f

/** Stateless sign-up UI. Same pattern as LoginScreen: draws [state], reports actions. */
@Composable
fun SignUpScreen(
    state: SignUpUiState,
    onEmailChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordConfirmChange: (String) -> Unit,
    onSignUpClick: () -> Unit,
    onBackToLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DesignScreen(
        background = R.drawable.bg_menu,
        modifier = modifier,
        keepAboveKeyboard = BOTTOM_Y + FIELD_HEIGHT,
    ) {
        DesignPanel(x = 270f, y = 90f, w = 1380f, h = 920f)
        DesignText("Sign Up", x = 270f, y = 120f, w = 1380f, h = 110f, size = 84f)

        DesignTextField(
            value = state.email, onValueChange = onEmailChange, placeholder = "Email",
            x = LEFT_X, y = TOP_Y, keyboardType = KeyboardType.Email, isError = state.emailError != null,
        )
        FieldError(state.emailError, LEFT_X, TOP_Y)
        DesignTextField(
            value = state.nickname, onValueChange = onNicknameChange, placeholder = "Nickname",
            x = RIGHT_X, y = TOP_Y, isError = state.nicknameError != null,
        )
        FieldError(state.nicknameError, RIGHT_X, TOP_Y)
        DesignTextField(
            value = state.password, onValueChange = onPasswordChange, placeholder = "Password",
            x = LEFT_X, y = BOTTOM_Y, keyboardType = KeyboardType.Password, isPassword = true,
            isError = state.passwordError != null,
        )
        FieldError(state.passwordError, LEFT_X, BOTTOM_Y)
        DesignTextField(
            value = state.passwordConfirm, onValueChange = onPasswordConfirmChange, placeholder = "Confirm password",
            x = RIGHT_X, y = BOTTOM_Y, keyboardType = KeyboardType.Password, isPassword = true,
            isError = state.passwordConfirmError != null,
            imeAction = ImeAction.Done, onDone = { if (state.canSubmit) onSignUpClick() },
        )
        FieldError(state.passwordConfirmError, RIGHT_X, BOTTOM_Y)

        state.errorMessage?.let { message ->
            DesignText(message, x = 270f, y = 630f, w = 1380f, h = 50f, size = 30f, color = ErrorRed)
        }

        DesignButton(
            R.drawable.btn_sign_up, x = 828f, y = 700f,
            contentDescription = "Sign up",
            onClick = onSignUpClick,
            enabled = state.canSubmit,
        )
        if (state.isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.place(1116f, 706f, 50f, 50f))
        }

        DesignText("Already have an account?", x = 270f, y = 820f, w = 1380f, h = 50f, size = 34f)
        DesignButton(R.drawable.btn_sign_in, x = 828f, y = 880f, contentDescription = "Sign in", onClick = onBackToLoginClick)
    }
}

/** A field's problem in small red text right under its box. */
@Composable
private fun DesignScope.FieldError(error: String?, x: Float, fieldY: Float) {
    if (error != null) {
        DesignText(error, x = x, y = fieldY + FIELD_HEIGHT + 4f, w = FIELD_WIDTH, h = 44f, size = 28f, color = ErrorRed)
    }
}

@Preview(name = "Empty", device = LANDSCAPE_PREVIEW)
@Composable
private fun SignUpScreenEmptyPreview() {
    AppTheme {
        SignUpScreen(
            state = SignUpUiState(),
            onEmailChange = {}, onNicknameChange = {}, onPasswordChange = {},
            onPasswordConfirmChange = {}, onSignUpClick = {}, onBackToLoginClick = {},
        )
    }
}

@Preview(name = "Errors", device = LANDSCAPE_PREVIEW)
@Composable
private fun SignUpScreenErrorPreview() {
    AppTheme {
        SignUpScreen(
            state = SignUpUiState(
                email = "test@puang",
                nickname = "puang",
                password = "1234",
                passwordConfirm = "12345",
                errorMessage = "This email is already registered.",
            ),
            onEmailChange = {}, onNicknameChange = {}, onPasswordChange = {},
            onPasswordConfirmChange = {}, onSignUpClick = {}, onBackToLoginClick = {},
        )
    }
}
