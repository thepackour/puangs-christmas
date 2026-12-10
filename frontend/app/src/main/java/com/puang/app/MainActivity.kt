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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.puang.app.data.AuthRepository
import com.puang.app.data.RoomRepository
import com.puang.app.data.TokenStore
import com.puang.app.ui.lobby.LobbyScreen
import com.puang.app.ui.lobby.LobbyViewModel
import com.puang.app.ui.login.LoginScreen
import com.puang.app.ui.login.LoginViewModel
import com.puang.app.ui.room.WaitingRoomScreen
import com.puang.app.ui.room.WaitingRoomViewModel
import com.puang.app.ui.signup.SignUpScreen
import com.puang.app.ui.signup.SignUpViewModel
import com.puang.app.ui.theme.AppTheme

/** Screens the app can show. Replace with Navigation Compose once there are more screens. */
private enum class Screen { Login, SignUp, Lobby, WaitingRoom, Game }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val tokenStore = TokenStore(applicationContext)
        val repository = AuthRepository()
        val roomRepository = RoomRepository(tokenStore)

        setContent {
            AppTheme {
                // Skip login if a token is already saved. Expiry is handled once refresh is added.
                var screen by rememberSaveable {
                    mutableStateOf(if (tokenStore.accessToken != null) Screen.Lobby else Screen.Login)
                }
                // Room the user is in, for the waiting room and game screens.
                var roomCode by rememberSaveable { mutableStateOf<String?>(null) }
                // Bumped on logout so login/sign-up/lobby get fresh ViewModels (old ones still say "logged in").
                var session by rememberSaveable { mutableIntStateOf(0) }
                // Bumped each time a room is entered, so re-joining the same code gets a fresh waiting room.
                var roomVisit by rememberSaveable { mutableIntStateOf(0) }
                val logOut = {
                    tokenStore.clear()
                    session++
                    roomCode = null
                    screen = Screen.Login
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val contentModifier = Modifier.padding(innerPadding)
                    when (screen) {
                        Screen.Login -> LoginRoute(
                            sessionKey = session,
                            repository = repository,
                            tokenStore = tokenStore,
                            onLoggedIn = { screen = Screen.Lobby },
                            onSignUpClick = { screen = Screen.SignUp },
                            modifier = contentModifier,
                        )

                        Screen.SignUp -> {
                            BackHandler { screen = Screen.Login }
                            SignUpRoute(
                                sessionKey = session,
                                repository = repository,
                                tokenStore = tokenStore,
                                onSignedUp = { screen = Screen.Lobby },
                                onBackToLogin = { screen = Screen.Login },
                                modifier = contentModifier,
                            )
                        }

                        Screen.Lobby -> LobbyRoute(
                            sessionKey = session,
                            repository = roomRepository,
                            onRoomEntered = { code ->
                                roomCode = code
                                roomVisit++
                                screen = Screen.WaitingRoom
                            },
                            onLoggedOut = logOut,
                            modifier = contentModifier,
                        )

                        Screen.WaitingRoom -> {
                            val code = roomCode
                            if (code == null) {
                                LaunchedEffect(Unit) { screen = Screen.Lobby }
                            } else {
                                WaitingRoomRoute(
                                    roomCode = code,
                                    visit = roomVisit,
                                    repository = roomRepository,
                                    tokenStore = tokenStore,
                                    onLeft = {
                                        roomCode = null
                                        screen = Screen.Lobby
                                    },
                                    onGameStarted = { screen = Screen.Game },
                                    onLoggedOut = logOut,
                                    modifier = contentModifier,
                                )
                            }
                        }

                        // TODO: replace with the in-game screen (feat/#18-in-game-screen).
                        Screen.Game -> Box(
                            modifier = contentModifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Game started! Room ${roomCode.orEmpty()}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginRoute(
    sessionKey: Int,
    repository: AuthRepository,
    tokenStore: TokenStore,
    onLoggedIn: () -> Unit,
    onSignUpClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: LoginViewModel = viewModel(
        key = "login-$sessionKey",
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
    sessionKey: Int,
    repository: AuthRepository,
    tokenStore: TokenStore,
    onSignedUp: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: SignUpViewModel = viewModel(
        key = "signup-$sessionKey",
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

@Composable
private fun LobbyRoute(
    sessionKey: Int,
    repository: RoomRepository,
    onRoomEntered: (String) -> Unit,
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: LobbyViewModel = viewModel(
        key = "lobby-$sessionKey",
        factory = viewModelFactory { initializer { LobbyViewModel(repository) } }
    )
    val state by vm.uiState.collectAsState()

    LaunchedEffect(state.enteredRoomCode) {
        state.enteredRoomCode?.let { code ->
            vm.onRoomEntered()
            onRoomEntered(code)
        }
    }
    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) onLoggedOut()
    }

    LobbyScreen(
        state = state,
        onCreateRoomClick = vm::createRoom,
        onRoomCodeChange = vm::onRoomCodeChange,
        onJoinClick = vm::joinRoom,
        onLogoutClick = onLoggedOut,
        modifier = modifier,
    )
}

@Composable
private fun WaitingRoomRoute(
    roomCode: String,
    visit: Int,
    repository: RoomRepository,
    tokenStore: TokenStore,
    onLeft: () -> Unit,
    onGameStarted: () -> Unit,
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keyed per visit so each time in a room gets a fresh ViewModel (and a new stream).
    val vm: WaitingRoomViewModel = viewModel(
        key = "room-$roomCode-$visit",
        factory = viewModelFactory { initializer { WaitingRoomViewModel(roomCode, repository, tokenStore) } },
    )
    val state by vm.uiState.collectAsState()

    // System back = leave the room.
    BackHandler { vm.leaveRoom() }

    LaunchedEffect(state.leftRoom, state.gameStarted, state.loggedOut) {
        if (state.loggedOut || state.leftRoom || state.gameStarted) {
            // The game screen opens its own stream.
            vm.disconnect()
        }
        when {
            state.loggedOut -> onLoggedOut()
            state.leftRoom -> onLeft()
            state.gameStarted -> onGameStarted()
        }
    }

    WaitingRoomScreen(
        state = state,
        onReadyClick = vm::toggleReady,
        onStartClick = vm::startGame,
        onLeaveClick = vm::leaveRoom,
        onEditSettingsClick = vm::openSettings,
        onSaveSettings = vm::saveSettings,
        onDismissSettings = vm::closeSettings,
        modifier = modifier,
    )
}
