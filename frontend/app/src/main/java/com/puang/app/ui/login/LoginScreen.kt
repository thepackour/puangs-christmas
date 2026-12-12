package com.puang.app.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.NightBackground
import com.puang.app.ui.theme.PixelButton
import com.puang.app.ui.theme.PixelImage
import com.puang.app.ui.theme.PixelPanel

/**
 * Stateless login UI. It only draws [state] and reports user actions through callbacks,
 * so the network/ViewModel layer can be attached later without touching this file.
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
    // Landscape: title on the left half, form on the right half.
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            PixelImage(R.drawable.logo_title, "Puang's Christmess", modifier = Modifier.height(170.dp))
        }
        Spacer(Modifier.width(32.dp))
        // Scrollable so the fields stay reachable when the keyboard takes most of the height.
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 400.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelPanel(modifier = Modifier.fillMaxWidth()) {
                LoginForm(state, onEmailChange, onPasswordChange, onLoginClick, onSignUpClick)
            }
        }
    }
}

@Composable
private fun ColumnScope.LoginForm(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit,
) {
    OutlinedTextField(
        value = state.email,
        onValueChange = onEmailChange,
        label = { Text("Email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = state.password,
        onValueChange = onPasswordChange,
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (state.canSubmit) onLoginClick() }),
        modifier = Modifier.fillMaxWidth(),
    )

    state.errorMessage?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(16.dp))
    PixelButton(
        text = "Log in",
        onClick = onLoginClick,
        enabled = state.canSubmit,
        loading = state.isLoading,
        height = 48.dp,
        fontSizeSp = 20,
        modifier = Modifier.fillMaxWidth(),
    )
    TextButton(onClick = onSignUpClick, modifier = Modifier.align(Alignment.CenterHorizontally)) {
        Text("Don't have an account? Sign up")
    }
}

@Preview(showBackground = true, name = "Empty", device = LANDSCAPE_PREVIEW)
@Composable
private fun LoginScreenEmptyPreview() {
    AppTheme {
        NightBackground {
        LoginScreen(
            state = LoginUiState(),
            onEmailChange = {}, onPasswordChange = {}, onLoginClick = {}, onSignUpClick = {},
        )
        }
    }
}

@Preview(showBackground = true, name = "Error", device = LANDSCAPE_PREVIEW)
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
