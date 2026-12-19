
package com.puang.app.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puang.app.data.NotLoggedInException
import com.puang.app.data.RoomRepository
import com.puang.app.data.TokenStore
import com.puang.app.data.game.GameMoveGateway
import com.puang.app.data.game.MoveRequest
import com.puang.app.data.realtime.GameEvent
import com.puang.app.data.realtime.Position
import com.puang.app.data.realtime.RoomEventsClient
import com.puang.app.data.realtime.RoomState
import com.puang.app.data.realtime.RoomStreamUpdate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GamePhase {
    Loading, Thinking, Moving, RoundEnd, GameOver
}

data class GameUiState(
    val roomCode: String = "",
    val myUserId: Long = -1L,
    val map: List<List<Int>> = emptyList(),
    val players: Map<Long, Position> = emptyMap(),
    val playerNames: Map<Long, String> = emptyMap(),
    val playerColors: Map<Long, Int> = emptyMap(),
    val blocks: Map<Int, Position> = emptyMap(),
    val round: Int = 0,
    val phase: GamePhase = GamePhase.Loading,
    val thinkingEndsAt: Long = 0,
    val moveDeadline: Long = 0,
    val clockOffsetMs: Long = 0,
    val actedThisRound: Boolean = false,
    val remainingBlockMoves: Int = 2,
    val selectedBlockId: Int? = null,
    val winnerIds: List<Long> = emptyList(),
    val connecting: Boolean = false,
    val requesting: Boolean = false,
    val error: String? = null,
) {
    fun serverNow(
        local: Long = System.currentTimeMillis()
    ): Long = local + clockOffsetMs

    fun canAct(
        now: Long = serverNow()
    ): Boolean =
        (phase == GamePhase.Moving ||
                phase == GamePhase.Thinking) &&
                now >= thinkingEndsAt &&
                now < moveDeadline &&
                !actedThisRound &&
                !requesting &&
                (selectedBlockId == null ||
                        remainingBlockMoves > 0) &&
                GameMoveGateway.ENABLE_REAL_MOVE_API
}

class GameViewModel(
    private val roomCode: String,
    private val tokenStore: TokenStore,
    private val roomRepository: RoomRepository,
    private val eventsClient: RoomEventsClient = RoomEventsClient(),
) : ViewModel() {

    private val me = tokenStore.userId ?: -1L

    private val _uiState = MutableStateFlow(
        GameUiState(
            roomCode = roomCode,
            myUserId = me
        )
    )

    val uiState: StateFlow<GameUiState> =
        _uiState.asStateFlow()

    private var stream: Job? = null

    private var remoteState = RoomState()

    init {
        connect()
    }

    fun selectPlayer() = _uiState.update {
        it.copy(
            selectedBlockId = null,
            error = null
        )
    }

    fun selectBlock(id: Int) = _uiState.update {
        if (it.blocks.containsKey(id)) {
            it.copy(
                selectedBlockId = id,
                error = null
            )
        } else {
            it
        }
    }

    fun clearError() = _uiState.update {
        it.copy(error = null)
    }

    private fun connect() {
        stream?.cancel()

        stream = viewModelScope.launch {
            eventsClient.connect(roomCode) {
                tokenStore.accessToken
            }.collect { update ->

                when (update) {
                    RoomStreamUpdate.Connected ->
                        _uiState.update {
                            it.copy(connecting = false)
                        }

                    is RoomStreamUpdate.Reconnecting ->
                        _uiState.update {
                            it.copy(
                                connecting = true,
                                error = "SSE 재연결 중 (${update.retryInMillis / 1000}초 후 재시도)"
                            )
                        }

                    is RoomStreamUpdate.Rejected ->
                        _uiState.update {
                            it.copy(
                                connecting = false,
                                error = "SSE 연결 거부: HTTP ${update.httpStatus}. 방/로그인 상태 확인"
                            )
                        }

                    is RoomStreamUpdate.Event ->
                        receive(update.event)
                }
            }
        }
    }

    private fun receive(event: GameEvent) {
        remoteState = remoteState.reduce(event)

        val now = System.currentTimeMillis()

        _uiState.update { old ->

            var s = old.copy(
                map = remoteState.map,
                players = remoteState.players,
                blocks = remoteState.blocks,
                round = event.round,
                clockOffsetMs = event.serverTime - now,
                connecting = false,
            )

            when (val p = event.payload) {

                is GameEvent.Payload.Snapshot -> {
                    val info = p.state.round

                    val phase = when (p.state.status) {
                        "ENDED" -> GamePhase.GameOver

                        "PLAYING" ->
                            if (
                                info != null &&
                                event.serverTime < info.thinkingEndsAt
                            ) {
                                GamePhase.Thinking
                            } else {
                                GamePhase.Moving
                            }

                        else -> GamePhase.Loading
                    }

                    s = s.copy(
                        phase = phase,
                        round = info?.number ?: event.round,
                        thinkingEndsAt = info?.thinkingEndsAt ?: 0,
                        moveDeadline = info?.moveDeadline ?: 0,
                        actedThisRound = me in (
                                info?.actedUserIds ?: emptyList()
                                ),
                        remainingBlockMoves =
                            info?.blockMovesLeft?.get(me) ?: 2,

                        playerNames =
                            p.state.players.associate {
                                it.userId to (
                                        it.nickname ?: "P${it.userId}"
                                        )
                            },

                        playerColors =
                            p.state.players.associate {
                                it.userId to it.colorIndex
                            },

                        error = null,
                    )
                }

                is GameEvent.Payload.Started -> {
                    s = s.copy(
                        phase = GamePhase.Thinking,

                        playerNames =
                            p.data.state.players.associate {
                                it.userId to (
                                        it.nickname ?: "P${it.userId}"
                                        )
                            },
                    )
                }

                is GameEvent.Payload.RoundStart ->
                    s = s.copy(
                        phase = GamePhase.Thinking,
                        thinkingEndsAt =
                            p.data.thinkingEndsAt,
                        moveDeadline =
                            p.data.moveDeadline,
                        actedThisRound = false,
                        selectedBlockId = null,
                        requesting = false,
                        error = null,
                    )

                is GameEvent.Payload.Moved ->
                    if (p.data.userId == me) {
                        s = s.copy(
                            actedThisRound = true,
                            requesting = false
                        )
                    }

                is GameEvent.Payload.BlockMove ->
                    if (p.data.movedBy == me) {
                        s = s.copy(
                            actedThisRound = true,
                            remainingBlockMoves =
                                p.data.remainingBlockMoves,
                            requesting = false,
                        )
                    }

                is GameEvent.Payload.RoundEnd ->
                    s = s.copy(
                        phase = GamePhase.RoundEnd
                    )

                is GameEvent.Payload.Ended ->
                    s = s.copy(
                        phase = GamePhase.GameOver,
                        winnerIds = p.data.winnerIds,
                        requesting = false,
                    )

                is GameEvent.Payload.Joined ->
                    s = s.copy(
                        playerNames =
                            s.playerNames + (
                                    p.data.userId to (
                                            p.data.nickname
                                                ?: "P${p.data.userId}"
                                            )
                                    ),

                        playerColors =
                            s.playerColors + (
                                    p.data.userId to
                                            p.data.colorIndex
                                    )
                    )

                is GameEvent.Payload.Left ->
                    s = s.copy(
                        playerNames =
                            s.playerNames - p.data.userId,
                        playerColors =
                            s.playerColors - p.data.userId,
                    )

                else -> Unit
            }

            s
        }
    }

    fun move(direction: Direction) {
        val s = _uiState.value

        if (!s.canAct()) {
            if (!GameMoveGateway.ENABLE_REAL_MOVE_API) {
                _uiState.update {
                    it.copy(
                        error = "백엔드 이동 API가 아직 연결되지 않았습니다."
                    )
                }
            }
            return
        }

        val token = tokenStore.accessToken ?: run {
            _uiState.update {
                it.copy(error = "로그인이 필요합니다.")
            }
            return
        }

        _uiState.update {
            it.copy(
                requesting = true,
                error = null
            )
        }

        viewModelScope.launch {
            val request = MoveRequest(
                targetType =
                    if (s.selectedBlockId == null)
                        "PLAYER"
                    else
                        "BLOCK",

                direction = direction.name,
                blockId = s.selectedBlockId,
            )

            GameMoveGateway.send(
                roomCode,
                token,
                request
            ).onFailure { e ->
                _uiState.update {
                    it.copy(
                        requesting = false,
                        error = e.message
                    )
                }
            }

        }
    }

    fun exit(afterExit: () -> Unit) {
        stream?.cancel()
        stream = null

        viewModelScope.launch {
            roomRepository.leaveRoom(roomCode)
            afterExit()
        }
    }

    override fun onCleared() {
        stream?.cancel()
        super.onCleared()
    }
}
