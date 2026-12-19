package com.puang.app.data.realtime

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RoomEventsClientTest {

    private val server = MockWebServer()
    private lateinit var client: RoomEventsClient

    @Before
    fun setUp() {
        server.start()
        client = RoomEventsClient(baseUrl = server.url("/").toString())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun receives_events_and_sends_token() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    "id:1\nevent:SNAPSHOT\ndata:" +
                        """{"type":"SNAPSHOT","roomCode":"AB12CD","round":1,"serverTime":1,"payload":{"map":[[0]],"players":[],"movableBlocks":[]}}""" +
                        "\n\n:ping\n\n" +
                        "id:2\nevent:PLAYER_LEFT\ndata:" +
                        """{"type":"PLAYER_LEFT","roomCode":"AB12CD","round":1,"serverTime":2,"payload":{"userId":7}}""" +
                        "\n\n"
                )
        )

        val updates = withTimeout(5000) { client.connect("AB12CD") { "token-1" }.take(3).toList() }

        assertEquals(RoomStreamUpdate.Connected, updates[0])
        assertTrue((updates[1] as RoomStreamUpdate.Event).event.payload is GameEvent.Payload.Snapshot)
        assertEquals(
            GameEvent.Payload.Left(PlayerLeft(7)),
            (updates[2] as RoomStreamUpdate.Event).event.payload,
        )

        val request = server.takeRequest()
        assertEquals("/api/rooms/AB12CD/events", request.path)
        assertEquals("Bearer token-1", request.getHeader("Authorization"))
    }

    @Test
    fun stops_when_not_a_member() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"isSuccess":false,"code":"ROOM403","message":"x"}""")
        )

        val updates = withTimeout(5000) { client.connect("AB12CD") { "t" }.toList() }

        assertEquals(listOf(RoomStreamUpdate.Rejected(403)), updates)
    }

    @Test
    fun reconnects_after_the_stream_closes() = runBlocking {
        val body = "event:ROUND_ENDED\ndata:" +
            """{"type":"ROUND_ENDED","roomCode":"AB12CD","round":1,"serverTime":1,"payload":null}""" + "\n\n"
        repeat(2) {
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(body))
        }

        val updates = withTimeout(5000) {
            client.connect("AB12CD") { "t" }.take(4).toList()
        }

        assertEquals(RoomStreamUpdate.Connected, updates[0])
        assertTrue(updates[1] is RoomStreamUpdate.Event)
        assertEquals(RoomStreamUpdate.Reconnecting(1000), updates[2])
        assertEquals(RoomStreamUpdate.Connected, updates[3])
        assertEquals(2, server.requestCount)
    }

    @Test
    fun backoff_grows_and_caps_at_ten_seconds() {
        assertEquals(
            listOf(1000L, 2000L, 4000L, 8000L, 10_000L, 10_000L),
            (1..6).map { RoomEventsClient.backoffMillis(it) },
        )
    }
}
