
package com.puang.app.data.realtime

import com.puang.app.data.RoomSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement


@Serializable
data class Position(
    val x: Int,
    val y: Int
)

@Serializable
data class RawGameEvent(
    val type: String,
    val roomCode: String,
    val round: Int,
    val serverTime: Long,
    val payload: JsonElement? = null,
)

@Serializable
data class SnapshotRoundInfo(
    val number: Int,
    val thinkingEndsAt: Long,
    val moveDeadline: Long,
    val actedUserIds: List<Long> = emptyList(),
    val blockMovesLeft: Map<Long, Int> = emptyMap(),
)

@Serializable
data class RoomSnapshot(
    val map: List<List<Int>>,
    val players: List<PlayerState>,
    val movableBlocks: List<BlockState>,

    // WAITING, PLAYING, ENDED
    val status: String = "WAITING",

    val hostId: Long? = null,
    val settings: RoomSettings = RoomSettings(),

    val round: SnapshotRoundInfo? = null,
) {

    @Serializable
    data class PlayerState(
        val userId: Long,
        val x: Int,
        val y: Int,
        val nickname: String? = null,
        val colorIndex: Int = 0,
        val ready: Boolean = false,
    )

    @Serializable
    data class BlockState(
        val id: Int,
        val x: Int,
        val y: Int,
    )
}

@Serializable
data class PlayerJoined(
    val userId: Long,
    val position: Position,
    val nickname: String? = null,
    val colorIndex: Int = 0,
)

@Serializable
data class PlayerLeft(
    val userId: Long,
    val hostId: Long? = null,
)

@Serializable
data class PlayerReady(
    val userId: Long,
    val ready: Boolean,
)

@Serializable
data class GameStarted(
    val state: RoomSnapshot,
)

@Serializable
data class RoundStarted(
    val thinkingEndsAt: Long,
    val moveDeadline: Long,
)

@Serializable
data class PlayerMoved(
    val userId: Long,
    val from: Position,
    val to: Position,
)

@Serializable
data class BlockMoved(
    val blockId: Int,
    val from: Position,
    val to: Position,
    val movedBy: Long,
    val remainingBlockMoves: Int,
)

@Serializable
data class RoundEnded(
    val notMoved: List<Long> = emptyList(),
)

@Serializable
data class GameEnded(
    val winnerIds: List<Long>,
)

data class GameEvent(
    val roomCode: String,
    val round: Int,
    val serverTime: Long,
    val payload: Payload,
) {

    sealed interface Payload {

        data class Snapshot(
            val state: RoomSnapshot
        ) : Payload

        data class Joined(
            val data: PlayerJoined
        ) : Payload

        data class Left(
            val data: PlayerLeft
        ) : Payload

        data class Ready(
            val data: PlayerReady
        ) : Payload

        data class SettingsChanged(
            val data: RoomSettings
        ) : Payload

        data class Started(
            val data: GameStarted
        ) : Payload

        data class RoundStart(
            val data: RoundStarted
        ) : Payload

        data class Moved(
            val data: PlayerMoved
        ) : Payload

        data class BlockMove(
            val data: BlockMoved
        ) : Payload

        data class RoundEnd(
            val data: RoundEnded
        ) : Payload

        data class Ended(
            val data: GameEnded
        ) : Payload

        data class Unknown(
            val type: String
        ) : Payload
    }

    companion object {

        fun parse(
            json: Json,
            data: String
        ): GameEvent? = runCatching {

            val raw =
                json.decodeFromString<RawGameEvent>(data)

            val p = raw.payload ?: JsonNull

            val payload = when (raw.type) {

                "SNAPSHOT" ->
                    Payload.Snapshot(
                        json.decodeFromJsonElement(p)
                    )

                "PLAYER_JOINED" ->
                    Payload.Joined(
                        json.decodeFromJsonElement(p)
                    )

                "PLAYER_LEFT" ->
                    Payload.Left(
                        json.decodeFromJsonElement(p)
                    )

                "PLAYER_READY" ->
                    Payload.Ready(
                        json.decodeFromJsonElement(p)
                    )

                "ROOM_SETTINGS_CHANGED" ->
                    Payload.SettingsChanged(
                        json.decodeFromJsonElement(p)
                    )

                "GAME_STARTED" ->
                    Payload.Started(
                        json.decodeFromJsonElement(p)
                    )

                "ROUND_STARTED" ->
                    Payload.RoundStart(
                        json.decodeFromJsonElement(p)
                    )

                "PLAYER_MOVED" ->
                    Payload.Moved(
                        json.decodeFromJsonElement(p)
                    )

                "BLOCK_MOVED" ->
                    Payload.BlockMove(
                        json.decodeFromJsonElement(p)
                    )

                "ROUND_ENDED" ->
                    Payload.RoundEnd(
                        if (p is JsonNull) {
                            RoundEnded()
                        } else {
                            json.decodeFromJsonElement(p)
                        }
                    )

                "GAME_ENDED" ->
                    Payload.Ended(
                        json.decodeFromJsonElement(p)
                    )

                else ->
                    Payload.Unknown(raw.type)
            }

            GameEvent(
                roomCode = raw.roomCode,
                round = raw.round,
                serverTime = raw.serverTime,
                payload = payload,
            )

        }.getOrNull()
    }
}
