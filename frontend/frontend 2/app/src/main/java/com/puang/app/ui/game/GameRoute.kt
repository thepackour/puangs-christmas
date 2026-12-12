
package com.puang.app.ui.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.puang.app.data.RoomRepository
import com.puang.app.data.TokenStore

@Composable
fun GameRoute(
    roomCode: String,
    visit: Int,
    tokenStore: TokenStore,
    roomRepository: RoomRepository,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: GameViewModel = viewModel(
        key = "game-$roomCode-$visit",
        factory = viewModelFactory {
            initializer {
                GameViewModel(
                    roomCode,
                    tokenStore,
                    roomRepository
                )
            }
        },
    )

    val state by vm.uiState.collectAsState()

    GameScreen(
        state = state,
        onSelectPlayer = vm::selectPlayer,
        onSelectBlock = vm::selectBlock,
        onDirection = vm::move,
        onExit = { vm.exit(onExit) },
        modifier = modifier,
    )
}
