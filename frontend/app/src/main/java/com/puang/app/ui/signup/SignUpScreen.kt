package com.puang.app.ui.signup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW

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
    // Landscape: fields in a 2x2 grid so the whole form fits without much scrolling.
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Create account", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        Column(modifier = Modifier.widthIn(max = 640.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SignUpField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    label = "Email",
                    error = state.emailError,
                    keyboardType = KeyboardType.Email,
                    modifier = Modifier.weight(1f),
                )
                SignUpField(
                    value = state.nickname,
                    onValueChange = onNicknameChange,
                    label = "Nickname",
                    error = state.nicknameError,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SignUpField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = "Password",
                    error = state.passwordError,
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    modifier = Modifier.weight(1f),
                )
                SignUpField(
                    value = state.passwordConfirm,
                    onValueChange = onPasswordConfirmChange,
                    label = "Confirm password",
                    error = state.passwordConfirmError,
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    onDone = { if (state.canSubmit) onSignUpClick() },
                    modifier = Modifier.weight(1f),
                )
            }

            state.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = onBackToLoginClick) {
                    Text("Already have an account? Log in")
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onSignUpClick,
                    enabled = state.canSubmit,
                    modifier = Modifier
                        .width(200.dp)
                        .height(48.dp),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Sign up")
                    }
                }
            }
        }
    }
}

@Composable
private fun SignUpField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = { if (error != null) Text(error) },
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}

@Preview(showBackground = true, name = "Empty", device = LANDSCAPE_PREVIEW)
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

@Preview(showBackground = true, name = "Errors", device = LANDSCAPE_PREVIEW)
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
