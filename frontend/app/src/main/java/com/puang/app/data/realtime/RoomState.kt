package com.puang.app.data.realtime

/** Where the room is in the game flow, as far as the stream has told us. */
enum class RoomPhase { Waiting, Thinking, Moving, RoundEnded, GameOver }

/** Name and color of a player in the room. [connected] is false while their app is disconnected. */
data class PlayerInfo(val nickname: String?, val colorIndex: Int, val connected: Boolean = true)

/**
 * Room state built only from stream events. The in-game screen can draw from this directly:
 * `state = state.reduce(event)` for every [RoomStreamUpdate.Event].
 */
data class RoomState(
    val roomCode: String = "",
    val round: Int = 0,
    val phase: RoomPhase = RoomPhase.Waiting,
    /** tiles[y][x], empty until the first SNAPSHOT. */
    val map: List<List<Int>> = emptyList(),
    val players: Map<Long, Position> = emptyMap(),
    /** Nickname and color of each player, in join order. */
    val playerInfo: Map<Long, PlayerInfo> = emptyMap(),
    val blocks: Map<Int, Position> = emptyMap(),
    /** Block moves left for each player, from SNAPSHOT and BLOCK_MOVED. */
    val remainingBlockMoves: Map<Long, Int> = emptyMap(),
    /** Players who already used their action this round. */
    val actedUserIds: Set<Long> = emptySet(),
    val hostId: Long? = null,
    /** Epoch ms on the server clock. Compare with [serverNow]. */
    val thinkingEndsAt: Long = 0,
    val moveDeadline: Long = 0,
    /** Players who reached the goal, in arrival order (index 0 is 1st place). */
    val ranking: List<Long> = emptyList(),
    /** serverTime - local time of the latest event, to turn deadlines into local countdowns. */
    val clockOffsetMillis: Long = 0,
) {
    /** 1st place once the game is over, otherwise empty. */
    val winnerIds: List<Long> get() = if (phase == RoomPhase.GameOver) ranking.take(1) else emptyList()

    /** True once the player has reached the goal. They no longer act or block anyone. */
    fun isFinished(userId: Long): Boolean = userId in ranking

    /** 1 for the first to arrive, null if not finished yet. */
    fun rankOf(userId: Long): Int? = ranking.indexOf(userId).takeIf { it >= 0 }?.plus(1)

    /** Current server time estimated from the local clock. */
    fun serverNow(localNow: Long = System.currentTimeMillis()): Long = localNow + clockOffsetMillis

    fun reduce(event: GameEvent, localNow: Long = System.currentTimeMillis()): RoomState {
        val base = copy(
            roomCode = event.roomCode,
            round = event.round,
            clockOffsetMillis = event.serverTime - localNow,
        )
        return when (val p = event.payload) {
            is GameEvent.Payload.Snapshot -> base.withSnapshot(p.state)
            is GameEvent.Payload.Started -> base.withSnapshot(p.data.state).copy(phase = RoomPhase.Thinking)
            is GameEvent.Payload.Joined -> base.copy(
                players = players + (p.data.userId to p.data.position),
                playerInfo = playerInfo + (p.data.userId to PlayerInfo(p.data.nickname, p.data.colorIndex)),
            )
            is GameEvent.Payload.Left -> base.copy(
                players = players - p.data.userId,
                playerInfo = playerInfo - p.data.userId,
                // The server drops a player who leaves mid-game from the ranking; keep the final one.
                ranking = if (phase == RoomPhase.GameOver) ranking else ranking - p.data.userId,
                hostId = p.data.hostId ?: hostId,
            )
            is GameEvent.Payload.Connection -> base.copy(
                playerInfo = playerInfo[p.data.userId]
                    ?.let { playerInfo + (p.data.userId to it.copy(connected = p.data.connected)) }
                    ?: playerInfo,
            )
            // Waiting room only; the waiting room screen keeps its own state for these.
            is GameEvent.Payload.Ready, is GameEvent.Payload.SettingsChanged -> base
            is GameEvent.Payload.RoundStart -> base.copy(
                phase = RoomPhase.Thinking,
                thinkingEndsAt = p.data.thinkingEndsAt,
                moveDeadline = p.data.moveDeadline,
                actedUserIds = emptySet(),
            )
            is GameEvent.Payload.Moved -> base.copy(
                phase = RoomPhase.Moving,
                players = players + (p.data.userId to p.data.to),
                actedUserIds = actedUserIds + p.data.userId,
                map = map.withTile(p.data.hitWall),
            )
            is GameEvent.Payload.BlockMove -> base.copy(
                phase = RoomPhase.Moving,
                blocks = blocks + (p.data.blockId to p.data.to),
                remainingBlockMoves = remainingBlockMoves + (p.data.movedBy to p.data.remainingBlockMoves),
                actedUserIds = actedUserIds + p.data.movedBy,
                map = map.withTile(p.data.hitWall),
            )
            is GameEvent.Payload.Finished -> base.copy(
                ranking = if (p.data.userId in ranking) ranking else ranking + p.data.userId,
            )
            is GameEvent.Payload.RoundEnd -> base.copy(phase = RoomPhase.RoundEnded)
            is GameEvent.Payload.Ended -> base.copy(
                phase = RoomPhase.GameOver,
                ranking = p.data.ranking.ifEmpty { p.data.winnerIds },
            )
            is GameEvent.Payload.Unknown -> base
        }
    }

    /** The phase from Thinking/Moving that applies at [serverTime]. */
    fun phaseAt(serverTime: Long): RoomPhase =
        if (phase == RoomPhase.Thinking && serverTime >= thinkingEndsAt) RoomPhase.Moving else phase

    private fun withSnapshot(s: RoomSnapshot): RoomState {
        val r = s.round
        return copy(
            map = s.map,
            players = s.players.associate { it.userId to Position(it.x, it.y) },
            playerInfo = s.players.associate { it.userId to PlayerInfo(it.nickname, it.colorIndex, it.connected) },
            blocks = s.movableBlocks.associate { it.id to Position(it.x, it.y) },
            hostId = s.hostId,
            remainingBlockMoves = r?.blockMovesLeft ?: remainingBlockMoves,
            actedUserIds = r?.actedUserIds?.toSet() ?: actedUserIds,
            thinkingEndsAt = r?.thinkingEndsAt ?: thinkingEndsAt,
            moveDeadline = r?.moveDeadline ?: moveDeadline,
            ranking = s.ranking,
            phase = when {
                s.status == "ENDED" -> RoomPhase.GameOver
                // phaseAt() turns it into Moving once the thinking time is over.
                s.status == "PLAYING" -> RoomPhase.Thinking
                else -> phase
            },
        )
    }

    private fun List<List<Int>>.withTile(change: TileChange?): List<List<Int>> {
        if (change == null || change.y !in indices || change.x !in this[change.y].indices) return this
        return mapIndexed { y, row ->
            if (y != change.y) row else row.mapIndexed { x, v -> if (x == change.x) change.tile else v }
        }
    }
}
