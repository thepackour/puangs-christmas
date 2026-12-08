package com.puang.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.puang.app.data.AuthRepository
import com.puang.app.data.TokenStore
import com.puang.app.ui.login.LoginScreen
import com.puang.app.ui.login.LoginViewModel
import com.puang.app.ui.signup.SignUpScreen
import com.puang.app.ui.signup.SignUpViewModel
import com.puang.app.ui.theme.AppTheme

/** Screens the app can show. Replace with Navigation Compose once there are more screens. */
private enum class Screen { Login, SignUp, Home }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val tokenStore = TokenStore(applicationContext)
        val repository = AuthRepository()

        setContent {
            AppTheme {
                // Skip login if a token is already saved. Expiry is handled once refresh is added.
                var screen by rememberSaveable {
                    mutableStateOf(if (tokenStore.accessToken != null) Screen.Home else Screen.Login)
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val contentModifier = Modifier.padding(innerPadding)
                    when (screen) {
                        Screen.Login -> LoginRoute(
                            repository = repository,
                            tokenStore = tokenStore,
                            onLoggedIn = { screen = Screen.Home },
                            onSignUpClick = { screen = Screen.SignUp },
                            modifier = contentModifier,
                        )

                        Screen.SignUp -> {
                            BackHandler { screen = Screen.Login }
                            SignUpRoute(
                                repository = repository,
                                tokenStore = tokenStore,
                                onSignedUp = { screen = Screen.Home },
                                onBackToLogin = { screen = Screen.Login },
                                modifier = contentModifier,
                            )
                        }

                        // TODO: replace with the room create/join screen
                        Screen.Home -> Box(
                            modifier = contentModifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Logged in!")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginRoute(
    repository: AuthRepository,
    tokenStore: TokenStore,
    onLoggedIn: () -> Unit,
    onSignUpClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: LoginViewModel = viewModel(
        factory = viewModelFactory { initializer { LoginViewModel(repository, tokenStore) } }
    )
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.isLoggedIn) {
        if (state.isLoggedIn) onLoggedIn()
    }

    LoginScreen(
        state = state,
        onEmailChange = vm::onEmailChange,
        onPasswordChange = vm::onPasswordChange,
        onLoginClick = vm::login,
        onSignUpClick = onSignUpClick,
        modifier = modifier,
    )
}

@Composable
private fun SignUpRoute(
    repository: AuthRepository,
    tokenStore: TokenStore,
    onSignedUp: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: SignUpViewModel = viewModel(
        factory = viewModelFactory { initializer { SignUpViewModel(repository, tokenStore) } }
    )
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.isSignedUp) {
        if (state.isSignedUp) onSignedUp()
    }

    SignUpScreen(
        state = state,
        onEmailChange = vm::onEmailChange,
        onNicknameChange = vm::onNicknameChange,
        onPasswordChange = vm::onPasswordChange,
        onPasswordConfirmChange = vm::onPasswordConfirmChange,
        onSignUpClick = vm::signUp,
        onBackToLoginClick = onBackToLogin,
        modifier = modifier,
    )
}
