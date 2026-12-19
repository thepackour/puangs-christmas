package com.puang.app.data.realtime

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit

/** What the room stream tells the screen. */
sealed interface RoomStreamUpdate {
    /** The stream is open. A SNAPSHOT event follows right after. */
    data object Connected : RoomStreamUpdate

    data class Event(val event: GameEvent) : RoomStreamUpdate

    /** The stream dropped. The client retries by itself after [retryInMillis]. */
    data class Reconnecting(val retryInMillis: Long) : RoomStreamUpdate

    /**
     * The server refused the stream (401 token, 403 not in the room, 404 no room).
     * The client stops; the screen should leave the room or log in again.
     */
    data class Rejected(val httpStatus: Int) : RoomStreamUpdate
}

/**
 * Listens to GET /api/rooms/{code}/events and reconnects when the stream drops.
 * Every (re)connect starts with a SNAPSHOT event, so the screen never needs to
 * catch up on missed events.
 */
class RoomEventsClient(
    private val baseUrl: String = "https://puang.sublumen.xyz/",
    private val json: Json = Json { ignoreUnknownKeys = true },
    httpClient: OkHttpClient = OkHttpClient(),
) {
    // The server sends a ping every 15 s, so 60 s without data means the stream is dead.
    private val sseClient = httpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Opens the room stream. Collect it while the game screen is shown;
     * cancelling the collector closes the connection.
     *
     * @param accessToken called on every (re)connect, so a refreshed token is picked up.
     */
    fun connect(roomCode: String, accessToken: () -> String?): Flow<RoomStreamUpdate> = flow {
        var failures = 0
        while (true) {
            var rejected = false
            var gotEvent = false
            openOnce(roomCode, accessToken()).collect { update ->
                if (update is RoomStreamUpdate.Rejected) rejected = true
                if (update is RoomStreamUpdate.Event) gotEvent = true
                emit(update)
            }
            if (rejected) return@flow

            failures = if (gotEvent) 1 else failures + 1
            val wait = backoffMillis(failures)
            emit(RoomStreamUpdate.Reconnecting(wait))
            delay(wait)
        }
    }

    /** One connection attempt. Completes when the stream closes or fails. */
    private fun openOnce(roomCode: String, token: String?): Flow<RoomStreamUpdate> = callbackFlow {
        val request = Request.Builder()
            .url("${baseUrl}api/rooms/$roomCode/events")
            .header("Accept", "text/event-stream")
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()

        val listener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                trySend(RoomStreamUpdate.Connected)
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                GameEvent.parse(json, data)?.let { trySend(RoomStreamUpdate.Event(it)) }
            }

            override fun onClosed(eventSource: EventSource) {
                channel.close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val status = response?.code
                if (status == 401 || status == 403 || status == 404) {
                    trySend(RoomStreamUpdate.Rejected(status))
                }
                channel.close()
            }
        }

        val source = EventSources.createFactory(sseClient).newEventSource(request, listener)
        awaitClose { source.cancel() }
    }

    internal companion object {
        /** 1 s, 2 s, 4 s, 8 s, then 10 s at most. */
        fun backoffMillis(failures: Int): Long =
            (1000L shl (failures - 1).coerceIn(0, 4)).coerceAtMost(10_000L)
    }
}
