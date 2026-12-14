package com.puang.app.ui.game

import com.puang.app.data.Direction
import com.puang.app.data.realtime.GameEvent
import com.puang.app.data.realtime.Position
import com.puang.app.data.realtime.RoomPhase
import com.puang.app.data.realtime.RoomState
import com.puang.app.ui.room.ConnectionStatus

/** What a swipe starts on: my own character or a movable block. */
sealed interface MoveTarget {
    data object Me : MoveTarget
    data class Block(val id: Int) : MoveTarget
}

/** One line of the "This round" log. A [Divider] starts a new round. */
sealed interface LogEntry {
    data class Divider(val round: Int) : LogEntry
    data class Message(val text: String, val colorIndex: Int? = null) : LogEntry
}

/** Everything the in-game screen needs to draw itself. */
data class GameUiState(
    val roomCode: String,
    val myUserId: Long?,
    val room: RoomState = RoomState(),
    val connection: ConnectionStatus = ConnectionStatus.Connecting,
    /** True until the first SNAPSHOT arrives. */
    val loading: Boolean = true,
    /** A move request is on its way to the server. */
    val sending: Boolean = false,
    val errorMessage: String? = null,
    val log: List<LogEntry> = emptyList(),
    val showLeaveDialog: Boolean = false,
    /** A Replay request is on its way to the server. */
    val replaying: Boolean = false,
    /** Navigation results: the screen leaves when one of these is set. */
    val leftRoom: Boolean = false,
    /** Replay worked: go back to this room's waiting room. */
    val backToRoom: Boolean = false,
    val loggedOut: Boolean = false,
) {
    val myPosition: Position? get() = myUserId?.let { room.players[it] }
    val myBlockMovesLeft: Int get() = myUserId?.let { room.remainingBlockMoves[it] } ?: BLOCK_MOVES_PER_GAME
    val iActed: Boolean get() = myUserId != null && myUserId in room.actedUserIds
    val iFinished: Boolean get() = myUserId != null && room.isFinished(myUserId)
    val isGameOver: Boolean get() = room.phase == RoomPhase.GameOver

    /** Players in join order, for the side panel. */
    val playerIds: List<Long> get() = room.playerInfo.keys.toList()

    fun nameOf(userId: Long): String =
        if (userId == myUserId) "You" else room.playerInfo[userId]?.nickname ?: "Player $userId"

    fun colorOf(userId: Long): Int = room.playerInfo[userId]?.colorIndex ?: 0

    /** False while the player's app is disconnected. */
    fun isConnected(userId: Long): Boolean = room.playerInfo[userId]?.connected ?: true

    /** True if a swipe may be sent at [serverNow]: moving phase, not acted or finished yet, nothing in flight. */
    fun canAct(serverNow: Long): Boolean =
        !sending && !iActed && !iFinished && room.phaseAt(serverNow) == RoomPhase.Moving

    /** Applies one stream event to the room and adds a log line for it. */
    fun reduce(event: GameEvent): GameUiState {
        // Names come from the state before the event, so a player who just left still has one.
        return copy(
            room = room.reduce(event),
            loading = false,
            log = (log + logFor(event)).takeLast(MAX_LOG),
        )
    }

    private fun logFor(event: GameEvent): List<LogEntry> = when (val p = event.payload) {
        is GameEvent.Payload.Started -> listOf(LogEntry.Message("Game started. Reach the goal first!"))
        is GameEvent.Payload.Finished -> listOf(
            LogEntry.Message("${nameOf(p.data.userId)} reached the goal! (${ordinal(p.data.rank)})", colorOf(p.data.userId))
        )
        is GameEvent.Payload.RoundStart -> listOf(LogEntry.Divider(event.round))
        is GameEvent.Payload.Moved -> {
            val d = p.data
            val dir = directionOf(d.from, d.to)
            val text = buildString {
                append(nameOf(d.userId))
                append(if (dir != null) " slid ${dir.name.lowercase()}" else " didn't move")
                if (d.hitWall != null) append(" and hit a wall")
            }
            listOf(LogEntry.Message(text, colorOf(d.userId)))
        }
        is GameEvent.Payload.BlockMove -> {
            val d = p.data
            val dir = directionOf(d.from, d.to)
            val text = buildString {
                append(nameOf(d.movedBy))
                append(" pushed a block")
                if (dir != null) append(" ${dir.name.lowercase()}")
                if (d.hitWall != null) append(" into a wall")
                append(" (${d.remainingBlockMoves} left)")
            }
            listOf(LogEntry.Message(text, colorOf(d.movedBy)))
        }
        is GameEvent.Payload.RoundEnd -> p.data.notMoved.map {
            LogEntry.Message("${nameOf(it)} didn't move in time", colorOf(it))
        }
        is GameEvent.Payload.Left -> listOf(LogEntry.Message("${nameOf(p.data.userId)} left the game"))
        is GameEvent.Payload.Ended -> listOf(LogEntry.Message("Everyone reached the goal. Game over!"))
        else -> emptyList()
    }

    companion object {
        const val BLOCK_MOVES_PER_GAME = 2
        const val MAP_SIZE = 16
        private const val MAX_LOG = 100
    }
}

/** 1 -> "1st", 2 -> "2nd", 3 -> "3rd", 4 -> "4th". */
fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

private fun directionOf(from: Position, to: Position): Direction? = when {
    to.x > from.x -> Direction.RIGHT
    to.x < from.x -> Direction.LEFT
    to.y > from.y -> Direction.DOWN
    to.y < from.y -> Direction.UP
    else -> null
}

/**
 * Where a slide from [from] toward [dir] would stop, as the server's Board.slide does it:
 * empty and goal tiles are passed, anything else, the map edge, players and blocks stop it.
 * Only a preview while dragging: the server has the final say.
 *
 * @return the cells passed, ending at the stop cell; empty if it can't move at all
 */
fun previewSlide(
    map: List<List<Int>>,
    from: Position,
    dir: Direction,
    occupied: Set<Position>,
): List<Position> {
    val path = mutableListOf<Position>()
    var x = from.x
    var y = from.y
    // A slide can't be longer than the map; the limit only guards against a bad map.
    val maxSteps = map.sumOf { it.size }
    while (path.size < maxSteps) {
        val nx = x + dir.dx
        val ny = y + dir.dy
        if (ny !in map.indices || nx !in map[ny].indices) break
        if (Position(nx, ny) in occupied) break
        val type = (map[ny][nx] shr 4) and 0x0F
        if (type != TILE_EMPTY && type != TILE_GOAL) break
        x = nx
        y = ny
        path += Position(x, y)
    }
    return path
}

private const val TILE_EMPTY = 0
private const val TILE_GOAL = 4
