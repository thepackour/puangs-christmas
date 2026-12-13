package com.puang.app.data

import kotlinx.serialization.Serializable

/*
 * Models for the room REST API (/api/rooms).
 * Live changes after loading come from the SSE stream (see realtime/GameEvents.kt).
 */

/** Body of POST /api/rooms and PATCH /api/rooms/{code}/settings. Null fields keep the current value. */
@Serializable
data class RoomSettingsRequest(
    val maxPlayers: Int? = null,
    val roundTimeSeconds: Int? = null,
    /** Id from GET /api/maps, e.g. "map-01". */
    val mapId: String? = null,
)

/** Which way a slide goes. The names are sent as-is to the server. */
enum class Direction(val dx: Int, val dy: Int) { UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0) }

/** Body of POST /api/rooms/{code}/move and POST /api/rooms/{code}/blocks/{blockId}/move. */
@Serializable
data class MoveRequest(val direction: Direction)

/** Body of PUT /api/rooms/{code}/ready. */
@Serializable
data class ReadyRequest(val ready: Boolean)

@Serializable
data class RoomSettings(
    val maxPlayers: Int = DEFAULT_MAX_PLAYERS,
    val roundTimeSeconds: Int = DEFAULT_ROUND_TIME,
    val mapId: String? = null,
    /** English map name to show, null if the room has no premade map. */
    val mapName: String? = null,
) {
    companion object {
        // Same limits as the server (GameRoom.RoomSettings).
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 4 // one per map corner
        const val MIN_ROUND_TIME = 10
        const val MAX_ROUND_TIME = 120
        const val DEFAULT_MAX_PLAYERS = 4
        const val DEFAULT_ROUND_TIME = 30
    }
}

/** Result of the room API. */
@Serializable
data class RoomResponse(
    val code: String,
    /** WAITING, PLAYING or ENDED */
    val status: String = "WAITING",
    val round: Int = 1,
    val hostId: Long? = null,
    val settings: RoomSettings = RoomSettings(),
    val players: List<RoomPlayer> = emptyList(),
)

@Serializable
data class RoomPlayer(
    val userId: Long,
    val nickname: String? = null,
    /** 0-3, also the spawn corner. See ui/theme/PlayerColors.kt */
    val colorIndex: Int = 0,
    val ready: Boolean = false,
    val host: Boolean = false,
    /** False while this player's app is disconnected. They stay in the room. */
    val connected: Boolean = true,
)

/** A premade map from GET /api/maps. */
@Serializable
data class MapInfo(
    val id: String,
    val name: String,
    /** tiles[y][x], 0-255, for the small preview. */
    val tiles: List<List<Int>> = emptyList(),
)

/** Result of GET /api/users/me. */
@Serializable
data class MyInfo(val userId: Long, val nickname: String)
