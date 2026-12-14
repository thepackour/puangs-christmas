package com.puang.app.data

import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Room API. Every call needs "Bearer <accessToken>" in [auth]. */
interface RoomApi {
    @POST("api/rooms")
    suspend fun createRoom(
        @Header("Authorization") auth: String,
        @Body body: RoomSettingsRequest,
    ): Response<ApiResponse<RoomResponse>>

    @GET("api/rooms/{code}")
    suspend fun getRoom(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
    ): Response<ApiResponse<RoomResponse>>

    @POST("api/rooms/{code}/join")
    suspend fun joinRoom(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
    ): Response<ApiResponse<RoomResponse>>

    @POST("api/rooms/{code}/leave")
    suspend fun leaveRoom(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
    ): Response<ApiResponse<JsonElement?>>

    @PUT("api/rooms/{code}/ready")
    suspend fun setReady(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
        @Body body: ReadyRequest,
    ): Response<ApiResponse<JsonElement?>>

    @PATCH("api/rooms/{code}/settings")
    suspend fun updateSettings(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
        @Body body: RoomSettingsRequest,
    ): Response<ApiResponse<RoomResponse>>

    @GET("api/maps")
    suspend fun getMaps(
        @Header("Authorization") auth: String,
    ): Response<ApiResponse<List<MapInfo>>>

    @POST("api/rooms/{code}/start")
    suspend fun startGame(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
    ): Response<ApiResponse<JsonElement?>>

    /** Replay after a game: the room goes back to the waiting room. */
    @POST("api/rooms/{code}/replay")
    suspend fun replay(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
    ): Response<ApiResponse<RoomResponse>>

    @POST("api/rooms/{code}/move")
    suspend fun move(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
        @Body body: MoveRequest,
    ): Response<ApiResponse<JsonElement?>>

    @POST("api/rooms/{code}/blocks/{blockId}/move")
    suspend fun moveBlock(
        @Header("Authorization") auth: String,
        @Path("code") code: String,
        @Path("blockId") blockId: Int,
        @Body body: MoveRequest,
    ): Response<ApiResponse<JsonElement?>>

    /** The logged-in user, for "Signed in as" on the main screen. */
    @GET("api/users/me")
    suspend fun getMyInfo(
        @Header("Authorization") auth: String,
    ): Response<ApiResponse<MyInfo>>
}
