package com.puang.app.ui.room

import com.puang.app.data.MapInfo
import com.puang.app.data.RoomPlayer
import com.puang.app.data.RoomSettings
import com.puang.app.data.realtime.GameEvent

enum class ConnectionStatus { Connecting, Connected, Reconnecting }

/** Which button is waiting for the server. */
enum class RoomAction { Ready, Start, Leave, Settings }

/** Everything the waiting room screen needs to draw itself. */
data class WaitingRoomUiState(
    val roomCode: String,
    val myUserId: Long?,
    val hostId: Long? = null,
    val settings: RoomSettings = RoomSettings(),
    /** In join order. */
    val players: List<RoomPlayer> = emptyList(),
    val connection: ConnectionStatus = ConnectionStatus.Connecting,
    val loading: RoomAction? = null,
    val errorMessage: String? = null,
    /** Premade maps the host can switch between; empty until loaded. */
    val maps: List<MapInfo> = emptyList(),
    /** Navigation results: the screen leaves when one of these is set. */
    val leftRoom: Boolean = false,
    val gameStarted: Boolean = false,
    val loggedOut: Boolean = false,
) {
    val isHost: Boolean get() = myUserId != null && myUserId == hostId
    val me: RoomPlayer? get() = players.firstOrNull { it.userId == myUserId }
    val isReady: Boolean get() = me?.ready == true
    val guests: List<RoomPlayer> get() = players.filter { it.userId != hostId }
    val everyoneReady: Boolean get() = guests.all { it.ready }
    val canStart: Boolean get() = isHost && everyoneReady && loading == null
    val emptySlots: Int get() = (settings.maxPlayers - players.size).coerceAtLeast(0)
    val currentMap: MapInfo? get() = maps.firstOrNull { it.id == settings.mapId }

    /** The host changes settings with the arrows, one request at a time. */
    val canEditSettings: Boolean get() = isHost && loading == null

    /** Max players can't go below the number of players already in the room. */
    val lowestMaxPlayers: Int get() = maxOf(RoomSettings.MIN_PLAYERS, players.size)

    /** Applies one stream event. Events that only matter in game are ignored here. */
    fun reduce(event: GameEvent): WaitingRoomUiState = when (val p = event.payload) {
        is GameEvent.Payload.Snapshot -> {
            val s = p.state
            copy(
                hostId = s.hostId,
                settings = s.settings,
                players = s.players.map {
                    RoomPlayer(
                        it.userId, it.nickname, it.colorIndex, it.ready,
                        host = it.userId == s.hostId, connected = it.connected,
                    )
                },
                gameStarted = gameStarted || s.status == "PLAYING",
            )
        }

        is GameEvent.Payload.Joined -> {
            val d = p.data
            if (players.any { it.userId == d.userId }) this
            else copy(players = players + RoomPlayer(d.userId, d.nickname, d.colorIndex))
        }

        is GameEvent.Payload.Left -> {
            val newHost = p.data.hostId ?: hostId
            copy(
                hostId = newHost,
                players = players
                    .filter { it.userId != p.data.userId }
                    .map { it.copy(host = it.userId == newHost, ready = it.ready && it.userId != newHost) },
                // Someone else removed us (e.g. a second device left the room).
                leftRoom = leftRoom || p.data.userId == myUserId,
            )
        }

        is GameEvent.Payload.Ready -> withReady(p.data.userId, p.data.ready)
        is GameEvent.Payload.Connection -> copy(
            players = players.map { if (it.userId == p.data.userId) it.copy(connected = p.data.connected) else it },
        )
        is GameEvent.Payload.SettingsChanged -> copy(settings = p.data)
        is GameEvent.Payload.Started -> copy(gameStarted = true)
        else -> this
    }

    fun withReady(userId: Long, ready: Boolean) = copy(
        players = players.map { if (it.userId == userId) it.copy(ready = ready) else it },
    )
}
