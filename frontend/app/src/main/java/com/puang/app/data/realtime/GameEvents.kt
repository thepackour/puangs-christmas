package com.puang.app.data.realtime

import com.puang.app.data.RoomSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement

/*
 * Models for the server's SSE stream: GET /api/rooms/{code}/events
 * See backend/docs/sse.md for the full list of events.
 */

/** A tile position. (0,0) is the top-left corner, x grows right, y grows down. */
@Serializable
data class Position(val x: Int, val y: Int)

/** The "data:" JSON of every event, before the payload is decoded. */
@Serializable
data class RawGameEvent(
    val type: String,
    val roomCode: String,
    val round: Int,
    val serverTime: Long,
    val payload: JsonElement? = null,
)

@Serializable
data class RoomSnapshot(
    /** tiles[y][x], 0-255. See maps/README.md for the values. */
    val map: List<List<Int>>,
    val players: List<PlayerState>,
    val movableBlocks: List<BlockState>,
    /** WAITING, PLAYING or ENDED */
    val status: String = "WAITING",
    val hostId: Long? = null,
    val settings: RoomSettings = RoomSettings(),
    /** Null before the game starts. */
    val round: RoundInfo? = null,
    /** Players who reached the goal so far, in arrival order (index 0 is 1st place). */
    val ranking: List<Long> = emptyList(),
) {
    /**
     * Round state, for an app that (re)connects mid-game.
     * Times are epoch ms on the server clock.
     */
    @Serializable
    data class RoundInfo(
        val number: Int,
        val thinkingEndsAt: Long,
        val moveDeadline: Long,
        val actedUserIds: List<Long> = emptyList(),
        /** userId -> block moves left in this game. */
        val blockMovesLeft: Map<Long, Int> = emptyMap(),
    )

    @Serializable
    data class PlayerState(
        val userId: Long,
        val x: Int,
        val y: Int,
        val nickname: String? = null,
        val colorIndex: Int = 0,
        val ready: Boolean = false,
        /** False while this player's app is disconnected. */
        val connected: Boolean = true,
    )

    @Serializable
    data class BlockState(val id: Int, val x: Int, val y: Int)
}

@Serializable
data class PlayerJoined(
    val userId: Long,
    val position: Position,
    val nickname: String? = null,
    val colorIndex: Int = 0,
)

/** [hostId] is the host after this player left (it changes when the host leaves). */
@Serializable
data class PlayerLeft(val userId: Long, val hostId: Long? = null)

@Serializable
data class PlayerReady(val userId: Long, val ready: Boolean)

/** A player's app lost ([connected] false) or got back its connection. They stay in the room. */
@Serializable
data class PlayerConnection(val userId: Long, val connected: Boolean)

@Serializable
data class GameStarted(val state: RoomSnapshot)

/** Times are epoch milliseconds on the server clock. */
@Serializable
data class RoundStarted(val thinkingEndsAt: Long, val moveDeadline: Long)

/** A map tile that changed, e.g. a breakable wall that was hit. [tile] is the new value (0-255). */
@Serializable
data class TileChange(val x: Int, val y: Int, val tile: Int)

@Serializable
data class PlayerMoved(
    val userId: Long,
    val from: Position,
    val to: Position,
    /** The breakable wall the player ran into, or null. */
    val hitWall: TileChange? = null,
)

@Serializable
data class BlockMoved(
    val blockId: Int,
    val from: Position,
    val to: Position,
    val movedBy: Long,
    val remainingBlockMoves: Int,
    /** The breakable wall the block ran into, or null. */
    val hitWall: TileChange? = null,
)

@Serializable
data class RoundEnded(val notMoved: List<Long> = emptyList())

/** A player stopped on a goal tile. [rank] starts at 1. The game goes on for the others. */
@Serializable
data class PlayerFinished(val userId: Long, val rank: Int)

/** Sent once every player has reached the goal. [ranking] is in arrival order, index 0 is 1st place. */
@Serializable
data class GameEnded(
    val winnerIds: List<Long> = emptyList(),
    val ranking: List<Long> = emptyList(),
)

/** One decoded event from the stream. */
data class GameEvent(
    val roomCode: String,
    val round: Int,
    val serverTime: Long,
    val payload: Payload,
) {
    sealed interface Payload {
        data class Snapshot(val state: RoomSnapshot) : Payload
        data class Joined(val data: PlayerJoined) : Payload
        data class Left(val data: PlayerLeft) : Payload
        data class Ready(val data: PlayerReady) : Payload
        data class Connection(val data: PlayerConnection) : Payload
        data class SettingsChanged(val data: RoomSettings) : Payload
        data class Started(val data: GameStarted) : Payload
        data class RoundStart(val data: RoundStarted) : Payload
        data class Moved(val data: PlayerMoved) : Payload
        data class BlockMove(val data: BlockMoved) : Payload
        data class Finished(val data: PlayerFinished) : Payload
        data class RoundEnd(val data: RoundEnded) : Payload
        data class Ended(val data: GameEnded) : Payload

        /** A type this app version does not know yet. Safe to ignore. */
        data class Unknown(val type: String) : Payload
    }

    companion object {
        /** Decodes one "data:" line. Returns null if the JSON is broken. */
        fun parse(json: Json, data: String): GameEvent? = runCatching {
            val raw = json.decodeFromString<RawGameEvent>(data)
            val p = raw.payload ?: JsonNull
            val payload = when (raw.type) {
                "SNAPSHOT" -> Payload.Snapshot(json.decodeFromJsonElement(p))
                "PLAYER_JOINED" -> Payload.Joined(json.decodeFromJsonElement(p))
                "PLAYER_LEFT" -> Payload.Left(json.decodeFromJsonElement(p))
                "PLAYER_READY" -> Payload.Ready(json.decodeFromJsonElement(p))
                "PLAYER_CONNECTION" -> Payload.Connection(json.decodeFromJsonElement(p))
                "ROOM_SETTINGS_CHANGED" -> Payload.SettingsChanged(json.decodeFromJsonElement(p))
                "GAME_STARTED" -> Payload.Started(json.decodeFromJsonElement(p))
                "ROUND_STARTED" -> Payload.RoundStart(json.decodeFromJsonElement(p))
                "PLAYER_MOVED" -> Payload.Moved(json.decodeFromJsonElement(p))
                "BLOCK_MOVED" -> Payload.BlockMove(json.decodeFromJsonElement(p))
                "PLAYER_FINISHED" -> Payload.Finished(json.decodeFromJsonElement(p))
                "ROUND_ENDED" -> Payload.RoundEnd(
                    if (p is JsonNull) RoundEnded() else json.decodeFromJsonElement(p)
                )
                "GAME_ENDED" -> Payload.Ended(json.decodeFromJsonElement(p))
                else -> Payload.Unknown(raw.type)
            }
            GameEvent(raw.roomCode, raw.round, raw.serverTime, payload)
        }.getOrNull()
    }
}
