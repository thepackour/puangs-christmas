package com.puang.app.ui.game

import com.puang.app.data.Direction
import com.puang.app.data.realtime.GameEvent
import com.puang.app.data.realtime.Position
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameUiStateTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun event(type: String, payload: String, round: Int = 1) =
        GameEvent.parse(json, """{"type":"$type","roomCode":"AB12CD","round":$round,"serverTime":1000,"payload":$payload}""")!!

    @Test
    fun preview_stops_before_wall_and_passes_goal() {
        // . G . W   (G = goal 0x40, W = wall 0x10)
        val map = listOf(listOf(0, 0x40, 0, 0x10))
        assertEquals(
            listOf(Position(1, 0), Position(2, 0)),
            previewSlide(map, Position(0, 0), Direction.RIGHT, emptySet()),
        )
    }

    @Test
    fun preview_stops_before_players_and_blocks() {
        val map = listOf(listOf(0, 0, 0, 0))
        assertEquals(
            listOf(Position(1, 0)),
            previewSlide(map, Position(0, 0), Direction.RIGHT, setOf(Position(2, 0))),
        )
        assertTrue(previewSlide(map, Position(0, 0), Direction.UP, emptySet()).isEmpty())
    }

    @Test
    fun log_and_turn_state_follow_events() {
        var state = GameUiState("AB12CD", myUserId = 1L)
        state = state.reduce(
            event(
                "SNAPSHOT",
                """{"map":[[0,0],[0,0]],"status":"PLAYING","movableBlocks":[],
                   "players":[{"userId":1,"x":0,"y":0,"nickname":"Ji"},{"userId":2,"x":1,"y":0,"nickname":"Pu","colorIndex":1}]}""",
            )
        )
        state = state.reduce(event("ROUND_STARTED", """{"thinkingEndsAt":2000,"moveDeadline":32000}""", round = 2))
        assertFalse(state.canAct(1500)) // still thinking
        assertTrue(state.canAct(2500))

        state = state.reduce(event("PLAYER_MOVED", """{"userId":1,"from":{"x":0,"y":0},"to":{"x":0,"y":1}}""", round = 2))
        assertFalse(state.canAct(2500)) // already moved this round

        state = state.reduce(event("PLAYER_LEFT", """{"userId":2}""", round = 2))
        assertEquals(
            listOf(
                LogEntry.Divider(2),
                LogEntry.Message("You slid down", 0),
                LogEntry.Message("Pu left the game"),
            ),
            state.log,
        )
    }
}
