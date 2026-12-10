package com.puang.app.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puang.app.data.NotLoggedInException
import com.puang.app.data.RoomRepository
import com.puang.app.data.RoomSettingsRequest
import com.puang.app.data.TokenStore
import com.puang.app.data.realtime.RoomEventsClient
import com.puang.app.data.realtime.RoomStreamUpdate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Waiting room: keeps the player list in sync through the room's SSE stream
 * and sends ready / start / settings / leave requests.
 */
class WaitingRoomViewModel(
    roomCode: String,
    private val repository: RoomRepository,
    private val tokenStore: TokenStore,
    private val eventsClient: RoomEventsClient = RoomEventsClient(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(WaitingRoomUiState(roomCode, myUserId = tokenStore.userId))
    val uiState: StateFlow<WaitingRoomUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null

    init {
        connect()
        loadMaps()
    }

    /** Maps change only with a server update, so loading them once per room is enough. */
    private fun loadMaps() {
        viewModelScope.launch {
            repository.getMaps().onSuccess { maps -> _uiState.update { it.copy(maps = maps) } }
        }
    }

    /** Listens to the room stream until the screen is closed. The client reconnects by itself. */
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

    fun toggleReady() {
        val ready = !_uiState.value.isReady
        run(RoomAction.Ready, { repository.setReady(_uiState.value.roomCode, ready) }) {
            // Also apply locally in case the stream is reconnecting right now.
            val me = it.myUserId
            if (me != null) it.withReady(me, ready) else it
        }
    }

    fun startGame() {
        if (!_uiState.value.canStart) return
        // GAME_STARTED from the stream moves everyone (including the host) to the game.
        run(RoomAction.Start, { repository.startGame(_uiState.value.roomCode) })
    }

    fun leaveRoom() {
        if (_uiState.value.loading == RoomAction.Leave) return
        _uiState.update { it.copy(loading = RoomAction.Leave, errorMessage = null) }
        viewModelScope.launch {
            // Leave the screen even if the request fails; the room drops us when it is deleted anyway.
            repository.leaveRoom(_uiState.value.roomCode)
            disconnect()
            _uiState.update { it.copy(loading = null, leftRoom = true) }
        }
    }

    fun openSettings() = _uiState.update { if (it.isHost) it.copy(showSettingsDialog = true) else it }

    fun closeSettings() = _uiState.update { it.copy(showSettingsDialog = false) }

    fun saveSettings(maxPlayers: Int, roundTimeSeconds: Int, mapId: String?) {
        val request = RoomSettingsRequest(maxPlayers, roundTimeSeconds, mapId)
        run(RoomAction.Settings, { repository.updateSettings(_uiState.value.roomCode, request) }) { state ->
            // Same values ROOM_SETTINGS_CHANGED will bring, applied now in case the stream is reconnecting.
            val map = state.maps.firstOrNull { it.id == mapId }
            state.copy(
                showSettingsDialog = false,
                settings = state.settings.copy(
                    maxPlayers = maxPlayers,
                    roundTimeSeconds = roundTimeSeconds,
                    mapId = mapId ?: state.settings.mapId,
                    mapName = map?.name ?: state.settings.mapName,
                ),
            )
        }
    }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    private fun <T> run(
        action: RoomAction,
        request: suspend () -> Result<T>,
        onSuccess: (WaitingRoomUiState) -> WaitingRoomUiState = { it },
    ) {
        if (_uiState.value.loading != null) return
        _uiState.update { it.copy(loading = action, errorMessage = null) }
        viewModelScope.launch {
            request()
                .onSuccess { _uiState.update { onSuccess(it.copy(loading = null)) } }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(loading = null, errorMessage = e.message, loggedOut = e is NotLoggedInException)
                    }
                }
        }
    }
}
