package com.puang.app.data

import kotlinx.serialization.json.JsonElement
import retrofit2.Response

/** Thrown when the saved token is missing or rejected, so the screen can go back to login. */
class NotLoggedInException : Exception("Your session has expired. Please log in again.")

class RoomRepository(
    private val tokenStore: TokenStore,
    private val api: RoomApi = ApiClient.roomApi,
) {
    suspend fun createRoom(settings: RoomSettingsRequest = RoomSettingsRequest()): Result<RoomResponse> =
        call("Create room") { api.createRoom(it, settings) }

    suspend fun getRoom(code: String): Result<RoomResponse> =
        call("Load room") { api.getRoom(it, code.normalized()) }

    suspend fun joinRoom(code: String): Result<RoomResponse> =
        call("Join room") { api.joinRoom(it, code.normalized()) }

    suspend fun leaveRoom(code: String): Result<Unit> =
        callNoResult("Leave room") { api.leaveRoom(it, code.normalized()) }

    suspend fun setReady(code: String, ready: Boolean): Result<Unit> =
        callNoResult("Ready") { api.setReady(it, code.normalized(), ReadyRequest(ready)) }

    suspend fun updateSettings(code: String, settings: RoomSettingsRequest): Result<RoomResponse> =
        call("Save settings") { api.updateSettings(it, code.normalized(), settings) }

    /** Premade maps the host can pick. */
    suspend fun getMaps(): Result<List<MapInfo>> =
        call("Load maps") { api.getMaps(it) }

    suspend fun startGame(code: String): Result<Unit> =
        callNoResult("Start game") { api.startGame(it, code.normalized()) }

    /**
     * Replay: turns the finished room back into a waiting room.
     * Fine to call after someone else already did; the server then just returns the waiting room.
     */
    suspend fun replay(code: String): Result<RoomResponse> =
        call("Replay") { api.replay(it, code.normalized()) }

    /**
     * Slides my character. The result also comes to everyone as PLAYER_MOVED,
     * so the screen draws the move from the stream, not from this response.
     */
    suspend fun move(code: String, direction: Direction): Result<Unit> =
        callNoResult("Move") { api.move(it, code.normalized(), MoveRequest(direction)) }

    /** Pushes movable block [blockId]. Uses one of my 2 block moves; the stream sends BLOCK_MOVED. */
    suspend fun moveBlock(code: String, blockId: Int, direction: Direction): Result<Unit> =
        callNoResult("Move block") { api.moveBlock(it, code.normalized(), blockId, MoveRequest(direction)) }

    suspend fun getMyInfo(): Result<MyInfo> =
        call("Load profile") { api.getMyInfo(it) }

    private fun String.normalized() = trim().uppercase()

    private suspend fun <T> call(
        action: String,
        request: suspend (auth: String) -> Response<ApiResponse<T>>,
    ): Result<T> = send(action, request).mapCatching { it ?: error("$action failed. (empty response)") }

    /** For APIs whose result is null on success. */
    private suspend fun <T> callNoResult(
        action: String,
        request: suspend (auth: String) -> Response<ApiResponse<T>>,
    ): Result<Unit> = send(action, request).map { }

    private suspend fun <T> send(
        action: String,
        request: suspend (auth: String) -> Response<ApiResponse<T>>,
    ): Result<T?> {
        val token = tokenStore.accessToken ?: return Result.failure(NotLoggedInException())
        val response = try {
            request("Bearer $token")
        } catch (e: Exception) {
            return Result.failure(Exception("Can't reach the server. Check your connection."))
        }

        val body = response.body()
        if (response.isSuccessful && body?.isSuccess == true) {
            return Result.success(body.result)
        }
        if (response.code() == 401) return Result.failure(NotLoggedInException())

        // For 4xx/5xx, Retrofit puts the ApiResponse JSON in errorBody(), not body().
        val error = response.errorBody()?.string()?.let { raw ->
            runCatching { ApiClient.json.decodeFromString<ApiResponse<JsonElement>>(raw) }.getOrNull()
        }
        return Result.failure(Exception(messageFor(error?.code, action, response.code())))
    }

    private fun messageFor(code: String?, action: String, httpStatus: Int): String = when (code) {
        "ROOM404" -> "Room not found. Check the code."
        "ROOM403" -> "You are not in this room."
        "ROOM4031" -> "Only the host can do this."
        "ROOM4091" -> "This room is full."
        "ROOM4092" -> "The game has already started."
        "ROOM4093" -> "Not everyone is ready yet."
        "ROOM4094" -> "Not enough players to start."
        "ROOM4095" -> "The game is not in progress."
        "ROOM4096" -> "Wait until the thinking time is over."
        "ROOM4097" -> "You already moved this round."
        "ROOM4098" -> "You have no block moves left."
        "ROOM4099" -> "Can't move that way. Something is right in front."
        "ROOM40910" -> "The game is still in progress."
        "ROOM4041" -> "That block doesn't exist."
        "ROOM400" -> "Max players can't be lower than the players in the room."
        "MAP400" -> "That map doesn't exist."
        "COMMON400" -> "Please check your input."
        else -> "$action failed. (HTTP $httpStatus)"
    }
}
