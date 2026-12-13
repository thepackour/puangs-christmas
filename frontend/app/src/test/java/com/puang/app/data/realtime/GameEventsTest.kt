package com.puang.app.data.realtime

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEventsTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun event(type: String, payload: String, round: Int = 1) =
        GameEvent.parse(json, """{"type":"$type","roomCode":"AB12CD","round":$round,"serverTime":1000,"payload":$payload}""")!!

    private val snapshot = event(
        "SNAPSHOT",
        """{"map":[[0,16],[34,0]],"players":[{"userId":1,"x":0,"y":0},{"userId":2,"x":1,"y":1}],"movableBlocks":[{"id":0,"x":1,"y":0}]}""",
    )

    @Test
    fun parses_snapshot() {
        val p = snapshot.payload as GameEvent.Payload.Snapshot
        assertEquals(listOf(listOf(0, 16), listOf(34, 0)), p.state.map)
        assertEquals(2, p.state.players.size)
        assertEquals("AB12CD", snapshot.roomCode)
    }

    @Test
    fun unknown_type_is_kept_as_unknown() {
        val e = event("SOMETHING_NEW", """{"a":1}""")
        assertEquals(GameEvent.Payload.Unknown("SOMETHING_NEW"), e.payload)
    }

    @Test
    fun broken_json_returns_null() {
        assertNull(GameEvent.parse(json, "not json"))
    }

    @Test
    fun round_ended_without_payload() {
        val e = GameEvent.parse(json, """{"type":"ROUND_ENDED","roomCode":"AB12CD","round":2,"serverTime":1000,"payload":null}""")!!
        assertEquals(GameEvent.Payload.RoundEnd(RoundEnded()), e.payload)
    }

    @Test
    fun reduce_applies_events_in_order() {
        var state = RoomState().reduce(snapshot, localNow = 900)
        assertEquals(Position(0, 0), state.players[1])
        assertEquals(100, state.clockOffsetMillis)

        state = state.reduce(event("ROUND_STARTED", """{"thinkingEndsAt":6000,"moveDeadline":36000}"""), localNow = 900)
        assertEquals(RoomPhase.Thinking, state.phase)
        assertEquals(RoomPhase.Moving, state.phaseAt(6000))

        state = state.reduce(event("PLAYER_MOVED", """{"userId":1,"from":{"x":0,"y":0},"to":{"x":0,"y":1}}"""))
        assertEquals(Position(0, 1), state.players[1])

        state = state.reduce(
            event("BLOCK_MOVED", """{"blockId":0,"from":{"x":1,"y":0},"to":{"x":1,"y":1},"movedBy":2,"remainingBlockMoves":1}""")
        )
        assertEquals(Position(1, 1), state.blocks[0])
        assertEquals(1, state.remainingBlockMoves[2])

        state = state.reduce(event("PLAYER_LEFT", """{"userId":2}"""))
        assertTrue(2L !in state.players)

        state = state.reduce(event("GAME_ENDED", """{"winnerIds":[1]}""", round = 3))
        assertEquals(RoomPhase.GameOver, state.phase)
        assertEquals(listOf(1L), state.winnerIds)
        assertEquals(3, state.round)
    }

    @Test
    fun players_are_ranked_in_goal_order() {
        var state = RoomState().reduce(
            event("SNAPSHOT", """{"map":[[0]],"players":[{"userId":1,"x":0,"y":0},{"userId":2,"x":0,"y":0}],"movableBlocks":[],"status":"PLAYING","ranking":[2]}""")
        )
        assertTrue(state.isFinished(2))
        assertEquals(1, state.rankOf(2))
        assertNull(state.rankOf(1))
        assertTrue(state.winnerIds.isEmpty())

        state = state.reduce(event("PLAYER_FINISHED", """{"userId":1,"rank":2}"""))
        assertEquals(listOf(2L, 1L), state.ranking)
        assertEquals(RoomPhase.Thinking, state.phase)

        state = state.reduce(event("GAME_ENDED", """{"winnerIds":[2],"ranking":[2,1]}"""))
        assertEquals(RoomPhase.GameOver, state.phase)
        assertEquals(listOf(2L, 1L), state.ranking)
        assertEquals(listOf(2L), state.winnerIds)
    }

    @Test
    fun snapshot_mid_game_restores_round_state() {
        val e = event(
            "SNAPSHOT",
            """{"map":[[0,0]],"players":[{"userId":1,"x":0,"y":0,"nickname":"Puang","colorIndex":2}],"movableBlocks":[],
               "status":"PLAYING","hostId":1,
               "round":{"number":4,"thinkingEndsAt":6000,"moveDeadline":36000,"actedUserIds":[1],"blockMovesLeft":{"1":1}}}""",
            round = 4,
        )
        val state = RoomState().reduce(e, localNow = 900)
        assertEquals(RoomPhase.Moving, state.phaseAt(7000))
        assertEquals(setOf(1L), state.actedUserIds)
        assertEquals(1, state.remainingBlockMoves[1])
        assertEquals(PlayerInfo("Puang", 2), state.playerInfo[1])
        assertEquals(36000, state.moveDeadline)
    }

    @Test
    fun hit_wall_updates_map_and_new_round_clears_acted() {
        var state = RoomState().reduce(snapshot)
        state = state.reduce(
            event("PLAYER_MOVED", """{"userId":1,"from":{"x":0,"y":0},"to":{"x":0,"y":0},"hitWall":{"x":0,"y":1,"tile":33}}""")
        )
        assertEquals(33, state.map[1][0])
        assertEquals(setOf(1L), state.actedUserIds)

        state = state.reduce(event("ROUND_STARTED", """{"thinkingEndsAt":6000,"moveDeadline":36000}""", round = 2))
        assertTrue(state.actedUserIds.isEmpty())
    }

    @Test
    fun player_connection_marks_player_offline_and_back() {
        var state = RoomState().reduce(snapshot)
        assertEquals(true, state.playerInfo[2]?.connected)

        state = state.reduce(event("PLAYER_CONNECTION", """{"userId":2,"connected":false}"""))
        assertEquals(false, state.playerInfo[2]?.connected)
        assertEquals(2, state.players.size) // still in the room

        state = state.reduce(event("PLAYER_CONNECTION", """{"userId":2,"connected":true}"""))
        assertEquals(true, state.playerInfo[2]?.connected)
    }
}
