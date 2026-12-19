package com.puang.app.ui.lobby

/** Everything the lobby screen needs to draw itself. */
data class LobbyUiState(
    val roomCode: String = "",
    /** Which button is waiting for the server, so only that one shows a spinner. */
    val loading: LobbyAction? = null,
    val errorMessage: String? = null,
    /** Set when a room was created or joined; the screen then moves to the waiting room. */
    val enteredRoomCode: String? = null,
    /** The saved token was rejected; go back to login. */
    val loggedOut: Boolean = false,
) {
    val isLoading: Boolean get() = loading != null
    val canJoin: Boolean get() = roomCode.length == ROOM_CODE_LENGTH && !isLoading

    companion object {
        const val ROOM_CODE_LENGTH = 6
    }
}

enum class LobbyAction { Create, Join }
