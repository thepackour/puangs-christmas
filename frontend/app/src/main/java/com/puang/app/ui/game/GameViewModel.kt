package com.puang.app.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puang.app.data.Direction
import com.puang.app.data.NotLoggedInException
import com.puang.app.data.RoomRepository
import com.puang.app.data.TokenStore
import com.puang.app.data.realtime.RoomEventsClient
import com.puang.app.data.realtime.RoomStreamUpdate
import com.puang.app.ui.room.ConnectionStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * In-game screen: draws the room from its SSE stream and sends move requests.
 * Moves are drawn when PLAYER_MOVED / BLOCK_MOVED arrive, so every player sees the same order.
 */
class GameViewModel(
    roomCode: String,
    private val repository: RoomRepository,
    private val tokenStore: TokenStore,
    private val eventsClient: RoomEventsClient = RoomEventsClient(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState(roomCode, myUserId = tokenStore.userId))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var errorJob: Job? = null

    init {
        connect()
    }

    private fun connect() {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            eventsClient.connect(_uiState.value.roomCode) { tokenStore.accessToken }.collect { update ->
                when (update) {
                    RoomStreamUpdate.Connected ->
                        _uiState.update { it.copy(connection = ConnectionStatus.Connected) }

                    is RoomStreamUpdate.Event ->
                        _uiState.update { it.reduce(update.event) }

                    is RoomStreamUpdate.Reconnecting ->
                        _uiState.update { it.copy(connection = ConnectionStatus.Reconnecting) }

                    // 401: token expired. 403/404: not in the room anymore, or the room is gone.
                    is RoomStreamUpdate.Rejected -> _uiState.update {
                        if (update.httpStatus == 401) it.copy(loggedOut = true) else it.copy(leftRoom = true)
                    }
                }
            }
        }
    }

    /** Stops listening to the room stream. Call when leaving this screen for good. */
    fun disconnect() {
        streamJob?.cancel()
        streamJob = null
    }

    /** Sends a swipe on my character or a block. Does nothing while another move is on its way. */
    fun move(target: MoveTarget, direction: Direction) {
        val state = _uiState.value
        if (!state.canAct(state.room.serverNow())) return
        if (target is MoveTarget.Block && state.myBlockMovesLeft <= 0) {
            showError("You have no block moves left.")
            return
        }
        _uiState.update { it.copy(sending = true, errorMessage = null) }
        viewModelScope.launch {
            val result = when (target) {
                MoveTarget.Me -> repository.move(state.roomCode, direction)
                is MoveTarget.Block -> repository.moveBlock(state.roomCode, target.id, direction)
            }
            _uiState.update { it.copy(sending = false) }
            result.onFailure { e ->
                if (e is NotLoggedInException) _uiState.update { it.copy(loggedOut = true) }
                else showError(e.message ?: "Move failed.")
            }
        }
    }

    fun openLeaveDialog() = _uiState.update { it.copy(showLeaveDialog = true) }

    fun closeLeaveDialog() = _uiState.update { it.copy(showLeaveDialog = false) }

    fun leaveRoom() {
        _uiState.update { it.copy(showLeaveDialog = false) }
        viewModelScope.launch {
            // Leave the screen even if the request fails; the room drops us when it is deleted anyway.
            repository.leaveRoom(_uiState.value.roomCode)
            disconnect()
            _uiState.update { it.copy(leftRoom = true) }
        }
    }

    /** Replay from the result screen: the server turns the room back into a waiting room. */
    fun replay() {
        if (_uiState.value.replaying) return
        _uiState.update { it.copy(replaying = true, errorMessage = null) }
        viewModelScope.launch {
            repository.replay(_uiState.value.roomCode)
                .onSuccess {
                    // The waiting room opens its own stream.
                    disconnect()
                    _uiState.update { it.copy(replaying = false, backToRoom = true) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(replaying = false) }
                    if (e is NotLoggedInException) _uiState.update { it.copy(loggedOut = true) }
                    else showError(e.message ?: "Replay failed.")
                }
        }
    }

    /** Shows [message] for a few seconds. */
    private fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
        errorJob?.cancel()
        errorJob = viewModelScope.launch {
            delay(ERROR_SHOW_MILLIS)
            _uiState.update { it.copy(errorMessage = null) }
        }
    }

    private companion object {
        const val ERROR_SHOW_MILLIS = 3_000L
    }
}
