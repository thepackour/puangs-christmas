
package com.puang.app.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.puang.app.data.realtime.Position
import com.puang.app.ui.theme.playerColor
import kotlinx.coroutines.delay
import kotlin.math.ceil

@Composable
fun GameScreen(
    state: GameUiState,
    onSelectPlayer: () -> Unit,
    onSelectBlock: (Int) -> Unit,
    onDirection: (Direction) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var localNow by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(Unit) {
        while (true) {
            localNow = System.currentTimeMillis()
            delay(150)
        }
    }

    val serverNow = state.serverNow(localNow)

    val thinking =
        state.phase == GamePhase.Thinking &&
                serverNow < state.thinkingEndsAt

    val timeRemaining = when {
        thinking ->
            (state.thinkingEndsAt - serverNow)
                .coerceAtLeast(0L)

        state.phase == GamePhase.Thinking ||
                state.phase == GamePhase.Moving ->
            (state.moveDeadline - serverNow)
                .coerceAtLeast(0L)

        else -> 0L
    }

    val seconds =
        ceil(timeRemaining / 1000.0).toInt()

    val canAct = state.canAct(serverNow)

    val canSelect =
        !thinking &&
                !state.actedThisRound &&
                !state.requesting &&
                (
                        state.phase == GamePhase.Moving ||
                                state.phase == GamePhase.Thinking
                        )

    BackHandler {
        onExit()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),

        verticalArrangement =
            Arrangement.spacedBy(10.dp),
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.SpaceBetween,
            verticalAlignment =
                Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Puang's Christmess",
                    style =
                        MaterialTheme.typography.titleMedium
                )

                Text(
                    "Room ${state.roomCode}",
                    style =
                        MaterialTheme.typography.labelSmall
                )
            }

            TextButton(onClick = onExit) {
                Text("나가기")
            }
        }

        if (state.phase == GamePhase.GameOver) {
            ResultPanel(
                won = if (state.winnerIds.isEmpty()) {
                    null
                } else {
                    state.myUserId in state.winnerIds
                },

                winnerIds = state.winnerIds,
                onExit = onExit
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {
                HudChip(
                    "라운드",
                    if (state.round == 0)
                        "-"
                    else
                        "${state.round}",
                    Modifier.weight(1f)
                )

                HudChip(
                    if (thinking)
                        "생각 시간"
                    else
                        "남은 시간",
                    "${seconds}초",
                    Modifier.weight(1f)
                )

                HudChip(
                    "블록 이동",
                    "${state.remainingBlockMoves}/2",
                    Modifier.weight(1f)
                )
            }
        }

        if (state.connecting) {
            Text(
                "SSE 연결 재시도 중...",
                color =
                    MaterialTheme.colorScheme.error
            )
        }

        state.error?.let { message ->
            Text(
                message,
                color =
                    MaterialTheme.colorScheme.error,
                style =
                    MaterialTheme.typography.bodySmall
            )
        }

        if (
            state.map.size == 16 &&
            state.map.all { it.size == 16 }
        ) {
            GameBoard(
                state = state,

                onSelectPlayer = {
                    if (canSelect) {
                        onSelectPlayer()
                    }
                },

                onSelectBlock = { id ->
                    if (canSelect) {
                        onSelectBlock(id)
                    }
                },
            )
        } else {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),

                    contentAlignment = Alignment.Center
                ) {
                    Text("16×16 맵 데이터 대기 중")
                }
            }
        }

        if (state.phase != GamePhase.GameOver) {

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(8.dp),

                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onSelectPlayer,
                    enabled = canSelect,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (state.selectedBlockId == null)
                            "✓ 내 캐릭터"
                        else
                            "내 캐릭터"
                    )
                }

                Text(
                    text =
                        if (state.selectedBlockId == null)
                            "선택: 내 캐릭터"
                        else
                            "선택: 색블럭 #${state.selectedBlockId}",

                    style =
                        MaterialTheme.typography.labelMedium,

                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {
                DirectionButton(
                    "↑",
                    Direction.UP,
                    canAct,
                    onDirection
                )

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    DirectionButton(
                        "←",
                        Direction.LEFT,
                        canAct,
                        onDirection
                    )

                    DirectionButton(
                        "↓",
                        Direction.DOWN,
                        canAct,
                        onDirection
                    )

                    DirectionButton(
                        "→",
                        Direction.RIGHT,
                        canAct,
                        onDirection
                    )
                }
            }
        }
    }
}

@Composable
private fun HudChip(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {
            Text(
                title,
                fontSize = 10.sp
            )

            Text(
                value,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DirectionButton(
    label: String,
    direction: Direction,
    enabled: Boolean,
    click: (Direction) -> Unit
) {
    Button(
        onClick = {
            click(direction)
        },

        enabled = enabled,

        modifier = Modifier.size(
            width = 74.dp,
            height = 48.dp
        )
    ) {
        Text(
            label,
            fontSize = 19.sp
        )
    }
}

@Composable
private fun ResultPanel(
    won: Boolean?,
    winnerIds: List<Long>,
    onExit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),

            verticalArrangement =
                Arrangement.spacedBy(12.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {
            Text(
                text = when (won) {
                    true -> "승리!"
                    false -> "게임 종료 · 패배"
                    null -> "게임 종료"
                },

                style =
                    MaterialTheme.typography.headlineMedium
            )

            Text(
                "승자 ID: ${
                    winnerIds.joinToString()
                        .ifEmpty { "없음" }
                }"
            )

            Button(onClick = onExit) {
                Text("로비로 나가기")
            }
        }
    }
}

@Composable
private fun GameBoard(
    state: GameUiState,
    onSelectPlayer: () -> Unit,
    onSelectBlock: (Int) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .border(1.dp, Color.DarkGray)
    ) {
        val cell = maxWidth / 16

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            for (y in 0 until 16) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (x in 0 until 16) {
                        val code = state.map[y][x]

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .border(
                                    0.3.dp,
                                    Color.Gray.copy(
                                        alpha = 0.5f
                                    )
                                )
                                .background(
                                    tileColor(code)
                                ),

                            contentAlignment =
                                Alignment.Center
                        ) {
                            TileVisual(code)
                        }
                    }
                }
            }
        }

        state.blocks.forEach { (id, pos) ->
            BoardPiece(
                keyLabel = "색블럭이미지 #$id",
                position = pos,
                cell = cell,
                color = Color(0xFFAB73CB),

                selected =
                    state.selectedBlockId == id,

                onClick = {
                    onSelectBlock(id)
                },
            )
        }

        state.players.forEach { (id, pos) ->
            BoardPiece(
                keyLabel =
                    if (id == state.myUserId)
                        "내캐릭터이미지"
                    else
                        "플레이어이미지",

                position = pos,
                cell = cell,

                color = playerColor(
                    state.playerColors[id]
                        ?: id.toInt().mod(4)
                ),

                selected =
                    id == state.myUserId &&
                            state.selectedBlockId == null,

                onClick =
                    if (id == state.myUserId)
                        onSelectPlayer
                    else
                        ({ }),
            )
        }
    }
}

@Composable
private fun TileVisual(code: Int) {
    val label =
        TileCodec.imagePlaceholder(code)

    if (TileCodec.type(code) == TileCodec.EMPTY) {
        return
    }

    Text(
        text = label,
        fontSize = 5.sp,
        lineHeight = 5.5.sp,
        maxLines = 3,
        softWrap = true,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.Clip,
        color = Color(0xFF102030)
    )
}

@Composable
private fun BoardPiece(
    keyLabel: String,
    position: Position,
    cell: Dp,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val animatedX by animateFloatAsState(
        targetValue = position.x.toFloat(),
        animationSpec = tween(
            durationMillis = 450
        ),
        label = "slide-x"
    )

    val animatedY by animateFloatAsState(
        targetValue = position.y.toFloat(),
        animationSpec = tween(
            durationMillis = 450
        ),
        label = "slide-y"
    )

    Box(
        modifier = Modifier
            .offset(
                x = cell * animatedX,
                y = cell * animatedY
            )
            .size(cell)
            .padding(1.dp)
            .background(
                color,
                RoundedCornerShape(3.dp)
            )
            .border(
                if (selected) 2.dp else 0.dp,

                if (selected)
                    Color.Black
                else
                    Color.Transparent,

                RoundedCornerShape(3.dp)
            )
            .clickable(
                onClick = onClick
            ),

        contentAlignment = Alignment.Center
    ) {
        Text(
            text = keyLabel,
            color = Color.White,
            fontSize = 5.sp,
            lineHeight = 5.5.sp,
            maxLines = 3,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Clip
        )
    }
}

private fun tileColor(code: Int): Color =
    when (TileCodec.type(code)) {

        TileCodec.EMPTY ->
            Color(0xFFF4F8F9)

        TileCodec.WALL ->
            Color(0xFFB1CDB2)

        TileCodec.BREAKABLE ->
            Color(0xFFE3BD8E)

        TileCodec.MOVABLE ->
            Color(0xFFD8B4E5)

        TileCodec.GOAL ->
            Color(0xFFFFE58B)

        else ->
            Color(0xFFE8E8E8)
    }
