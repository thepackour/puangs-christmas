package com.puang.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.puang.app.ui.login.LoginScreen
import com.puang.app.ui.login.LoginUiState
import com.puang.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                // Temporary local state. Replaced by LoginViewModel when the login API is wired up.
                var state by remember { mutableStateOf(LoginUiState()) }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    LoginScreen(
                        state = state,
                        onEmailChange = { state = state.copy(email = it, errorMessage = null) },
                        onPasswordChange = { state = state.copy(password = it, errorMessage = null) },
                        onLoginClick = { /* TODO: call login API */ },
                        onSignUpClick = { /* TODO: navigate to sign-up screen */ },
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}
