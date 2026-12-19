package com.puang.app.data.realtime

/** Where the room is in the game flow, as far as the stream has told us. */
enum class RoomPhase { Waiting, Thinking, Moving, RoundEnded, GameOver }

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
    val blocks: Map<Int, Position> = emptyMap(),
    /** Block moves left for each player, as far as BLOCK_MOVED told us. */
    val remainingBlockMoves: Map<Long, Int> = emptyMap(),
    /** Epoch ms on the server clock. Compare with [serverNow]. */
    val thinkingEndsAt: Long = 0,
    val moveDeadline: Long = 0,
    val winnerIds: List<Long> = emptyList(),
    /** serverTime - local time of the latest event, to turn deadlines into local countdowns. */
    val clockOffsetMillis: Long = 0,
) {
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
            is GameEvent.Payload.Joined -> base.copy(players = players + (p.data.userId to p.data.position))
            is GameEvent.Payload.Left -> base.copy(players = players - p.data.userId)
            // Waiting room only; the waiting room screen keeps its own state for these.
            is GameEvent.Payload.Ready, is GameEvent.Payload.SettingsChanged -> base
            is GameEvent.Payload.RoundStart -> base.copy(
                phase = RoomPhase.Thinking,
                thinkingEndsAt = p.data.thinkingEndsAt,
                moveDeadline = p.data.moveDeadline,
            )
            is GameEvent.Payload.Moved -> base.copy(
                phase = RoomPhase.Moving,
                players = players + (p.data.userId to p.data.to),
            )
            is GameEvent.Payload.BlockMove -> base.copy(
                phase = RoomPhase.Moving,
                blocks = blocks + (p.data.blockId to p.data.to),
                remainingBlockMoves = remainingBlockMoves + (p.data.movedBy to p.data.remainingBlockMoves),
            )
            is GameEvent.Payload.RoundEnd -> base.copy(phase = RoomPhase.RoundEnded)
            is GameEvent.Payload.Ended -> base.copy(phase = RoomPhase.GameOver, winnerIds = p.data.winnerIds)
            is GameEvent.Payload.Unknown -> base
        }
    }

    /** The phase from Thinking/Moving that applies at [serverTime]. */
    fun phaseAt(serverTime: Long): RoomPhase =
        if (phase == RoomPhase.Thinking && serverTime >= thinkingEndsAt) RoomPhase.Moving else phase

    private fun withSnapshot(s: RoomSnapshot) = copy(
        map = s.map,
        players = s.players.associate { it.userId to Position(it.x, it.y) },
        blocks = s.movableBlocks.associate { it.id to Position(it.x, it.y) },
    )
}
