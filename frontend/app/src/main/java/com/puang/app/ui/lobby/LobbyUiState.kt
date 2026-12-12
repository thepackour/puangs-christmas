package com.puang.app.ui.lobby

/** Everything the lobby screen needs to draw itself. */
data class LobbyUiState(
    /** Shown as "Signed in as [nickname]"; null until loaded. */
    val nickname: String? = null,
    val roomCode: String = "",
    /** The room code dialog opened by "Join Room". */
    val showJoinDialog: Boolean = false,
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
