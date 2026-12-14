package com.puang.app.ui.lobby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puang.app.data.NotLoggedInException
import com.puang.app.data.RoomRepository
import com.puang.app.data.RoomResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LobbyViewModel(
    private val repository: RoomRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LobbyUiState())
    val uiState: StateFlow<LobbyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getMyInfo().onSuccess { me -> _uiState.update { it.copy(nickname = me.nickname) } }
        }
    }

    fun openJoinDialog() = _uiState.update { it.copy(showJoinDialog = true, errorMessage = null) }

    fun closeJoinDialog() = _uiState.update { it.copy(showJoinDialog = false, roomCode = "", errorMessage = null) }

    /** Keeps only letters and digits, upper case, at most 6 characters. */
    fun onRoomCodeChange(value: String) = _uiState.update {
        val code = value.filter(Char::isLetterOrDigit).uppercase().take(LobbyUiState.ROOM_CODE_LENGTH)
        it.copy(roomCode = code, errorMessage = null)
    }

    /** Creates a room with the default settings. The host can change them in the waiting room. */
    fun createRoom() = run(LobbyAction.Create) { repository.createRoom() }

    fun joinRoom() {
        if (!_uiState.value.canJoin) return
        run(LobbyAction.Join) { repository.joinRoom(_uiState.value.roomCode) }
    }

    /** Call after moving to the waiting room, so coming back to the lobby does not jump again. */
    fun onRoomEntered() = _uiState.update { it.copy(enteredRoomCode = null, roomCode = "", showJoinDialog = false) }

    private fun run(action: LobbyAction, request: suspend () -> Result<RoomResponse>) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(loading = action, errorMessage = null) }
        viewModelScope.launch {
            request()
                .onSuccess { room -> _uiState.update { it.copy(loading = null, enteredRoomCode = room.code) } }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(loading = null, errorMessage = e.message, loggedOut = e is NotLoggedInException)
                    }
                }
        }
    }
}
