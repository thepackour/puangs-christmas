
package com.puang.app.data.game

import com.puang.app.data.ApiResponse
import com.puang.app.data.ApiClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class MoveRequest(
    val targetType: String,
    val direction: String,
    val blockId: Int? = null,
)

interface GameMoveApi {

    @POST("api/rooms/{code}/move")
    suspend fun move(
        @Header("Authorization")
        authorization: String,

        @Path("code")
        code: String,

        @Body
        body: MoveRequest,
    ): Response<ApiResponse<JsonElement?>>
}

object GameMoveGateway {

    const val ENABLE_REAL_MOVE_API = true

    private val api: GameMoveApi =
        Retrofit.Builder()
            .baseUrl("https://puang.sublumen.xyz/")
            .addConverterFactory(
                ApiClient.json.asConverterFactory(
                    "application/json".toMediaType()
                )
            )
            .build()
            .create(GameMoveApi::class.java)

    suspend fun send(
        code: String,
        token: String,
        request: MoveRequest,
    ): Result<Unit> = runCatching {

        require(ENABLE_REAL_MOVE_API) {
            "이동 기능을 사용할 수 없습니다."
        }

        val reply = api.move(
            "Bearer $token",
            code,
            request
        )

        require(
            reply.isSuccessful &&
                    reply.body()?.isSuccess == true
        ) {
            "이동 실패: HTTP ${reply.code()}"
        }
    }
}
