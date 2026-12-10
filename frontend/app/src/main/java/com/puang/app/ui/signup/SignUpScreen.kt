package com.puang.app.ui.signup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Create account", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(32.dp))

        SignUpField(
            value = state.email,
            onValueChange = onEmailChange,
            label = "Email",
            error = state.emailError,
            keyboardType = KeyboardType.Email,
        )
        SignUpField(
            value = state.nickname,
            onValueChange = onNicknameChange,
            label = "Nickname",
            error = state.nicknameError,
        )
        SignUpField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = "Password",
            error = state.passwordError,
            keyboardType = KeyboardType.Password,
            isPassword = true,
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
        )

        state.errorMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSignUpClick,
            enabled = state.canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text("Sign up")
            }
        }
        TextButton(onClick = onBackToLoginClick) {
            Text("Already have an account? Log in")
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
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview(showBackground = true, name = "Empty")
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

@Preview(showBackground = true, name = "Errors")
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
