package com.puang.app.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.puang.app.data.Direction
import com.puang.app.data.realtime.PlayerInfo
import com.puang.app.data.realtime.Position
import com.puang.app.data.realtime.RoomPhase
import com.puang.app.data.realtime.RoomState
import com.puang.app.ui.room.ConnectionStatus
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.ButtonLavenderText
import com.puang.app.ui.theme.ButtonYellowBottom
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.Navy
import com.puang.app.ui.theme.NightBackground
import com.puang.app.ui.theme.NightBottom
import com.puang.app.ui.theme.OfflineGray
import com.puang.app.ui.theme.PanelLight
import com.puang.app.ui.theme.PixelButton
import com.puang.app.ui.theme.PixelFont
import com.puang.app.ui.theme.playerColor
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * Stateless in-game UI (landscape). The map fills the screen behind everything.
 *
 * - Top, text only with a shadow: round at 1/4 of the width, THINK/MOVE and time left in the middle,
 *   my block moves left at 3/4.
 * - Bottom left: players (others' block moves as "1/2") and the room code.
 * - Bottom right: round "my position" button, like a map app, that brings the camera back to me.
 * - The night gradient stays at the left and right edges behind the text.
 * Leaving is the system back button (with a confirm dialog), there is no X button.
 */
@Composable
fun GameScreen(
    state: GameUiState,
    onSwipe: (MoveTarget, Direction) -> Unit,
    onLeaveConfirm: () -> Unit,
    onLeaveDismiss: () -> Unit,
    onReplayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Ticks so the countdowns and the THINK -> MOVE switch update on their own.
    val localNow by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(200)
            value = System.currentTimeMillis()
        }
    }
    val serverNow = state.room.serverNow(localNow)
    // Camera follows my character until the map is dragged; the button turns it back on.
    var followMe by rememberSaveable { mutableStateOf(true) }

    Box(modifier = modifier.fillMaxSize()) {
        GameBoard(
            state = state,
            followMe = followMe,
            onFollowMeChange = { followMe = it },
            onSwipe = onSwipe,
        )

        // Night gradient at both edges (kept from the previous layout), under the text.
        EdgeGradient(Alignment.CenterStart, listOf(NightBottom.copy(alpha = 0.8f), Color.Transparent))
        EdgeGradient(Alignment.CenterEnd, listOf(Color.Transparent, NightBottom.copy(alpha = 0.8f)))

        TopHud(state, serverNow)

        // Bottom left: players and room code.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            state.playerIds.forEach { id -> PlayerStatusRow(state, id) }
            Spacer(Modifier.height(4.dp))
            ShadowText("ROOM ${state.roomCode}", fontSize = 12.sp)
        }

        MyPositionButton(
            active = followMe,
            onClick = { followMe = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )

        if (state.connection == ConnectionStatus.Reconnecting) {
            ShadowText(
                "Reconnecting…",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
            )
        }

        state.errorMessage?.let { message ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp),
            ) {
                Text(
                    message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        if (state.loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        if (state.isGameOver) {
            ResultOverlay(state, onReplayClick = onReplayClick)
        }
    }

    if (state.showLeaveDialog) {
        AlertDialog(
            onDismissRequest = onLeaveDismiss,
            title = { Text("Leave the game?") },
            text = { Text("You can't come back to this game once you leave.") },
            confirmButton = { TextButton(onClick = onLeaveConfirm) { Text("Leave") } },
            dismissButton = { TextButton(onClick = onLeaveDismiss) { Text("Stay") } },
        )
    }
}

@Composable
private fun BoxScope.EdgeGradient(alignment: Alignment, colors: List<Color>) {
    Box(
        modifier = Modifier
            .align(alignment)
            .fillMaxHeight()
            .width(170.dp)
            .background(Brush.horizontalGradient(colors)),
    )
}

/** White pixel-font text with a drop shadow and no background, readable on the snow and the night sky. */
@Composable
private fun ShadowText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    color: Color = Color.White,
    fontWeight: FontWeight = FontWeight.Bold,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = PixelFont,
            fontWeight = fontWeight,
            fontSize = fontSize,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(2f, 2f), blurRadius = 3f),
        ),
    )
}

/** Round at 1/4 of the width, phase and time in the middle, my block moves at 3/4. */
@Composable
private fun TopHud(state: GameUiState, serverNow: Long) {
    val room = state.room
    val phase = room.phaseAt(serverNow)
    val (title, seconds) = when (phase) {
        RoomPhase.Thinking -> "THINK" to secondsLeft(room.thinkingEndsAt, serverNow)
        RoomPhase.Moving -> "MOVE" to secondsLeft(room.moveDeadline, serverNow)
        RoomPhase.RoundEnded -> "ROUND OVER" to null
        RoomPhase.GameOver -> "GAME OVER" to null
        RoomPhase.Waiting -> "GET READY" to null
    }
    val hint = when {
        phase == RoomPhase.GameOver -> ""
        state.iFinished -> "You finished ${ordinal(room.rankOf(state.myUserId!!) ?: 0)}! Waiting for others"
        phase == RoomPhase.Thinking -> "Plan your move"
        phase == RoomPhase.Moving && state.iActed -> "Waiting for others"
        phase == RoomPhase.Moving && state.sending -> "Sending…"
        phase == RoomPhase.Moving -> "Your move!"
        else -> ""
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        val w = maxWidth
        ShadowText(
            "ROUND ${room.round.coerceAtLeast(1)}",
            modifier = Modifier.align(Alignment.TopCenter).offset(x = w * -0.25f),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ShadowText(if (seconds != null) "$title ${seconds}s" else title)
            if (hint.isNotEmpty()) ShadowText(hint, fontSize = 10.sp, fontWeight = FontWeight.Normal)
        }
        ShadowText(
            "BLOCKS ${state.myBlockMovesLeft}/${GameUiState.BLOCK_MOVES_PER_GAME}",
            modifier = Modifier.align(Alignment.TopCenter).offset(x = w * 0.25f),
        )
    }
}

private fun secondsLeft(until: Long, now: Long): Int = ceil((until - now).coerceAtLeast(0) / 1000.0).toInt()

/**
 * One player: color dot, name, moved or not this round, and block moves left as "1/2" for others.
 * A player who reached the goal shows their place ("1st") instead.
 * A player whose app is disconnected is shown in gray with "Offline".
 */
@Composable
private fun PlayerStatusRow(state: GameUiState, userId: Long) {
    val isMe = userId == state.myUserId
    val online = state.isConnected(userId)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(if (online) playerColor(state.colorOf(userId)) else OfflineGray, CircleShape)
                .border(1.dp, Color.White, CircleShape),
        )
        ShadowText(
            state.nameOf(userId),
            fontSize = 12.sp,
            color = if (online) Color.White else OfflineGray,
            modifier = Modifier.widthIn(max = 110.dp),
        )
        val acted = userId in state.room.actedUserIds
        val rank = state.room.rankOf(userId)
        ShadowText(
            when {
                rank != null -> ordinal(rank)
                acted -> "Moved"
                !online -> "Offline"
                else -> "…"
            },
            fontSize = 11.sp,
            color = when {
                rank != null || acted -> ButtonYellowBottom
                !online -> OfflineGray
                else -> Color.White.copy(alpha = 0.8f)
            },
            fontWeight = FontWeight.Normal,
        )
        if (!isMe && rank == null) {
            val left = state.room.remainingBlockMoves[userId] ?: GameUiState.BLOCK_MOVES_PER_GAME
            ShadowText("$left/${GameUiState.BLOCK_MOVES_PER_GAME}", fontSize = 11.sp, fontWeight = FontWeight.Normal)
        }
    }
}

/**
 * Round button like the "my location" button in map apps. Filled while the camera follows me;
 * outlined after the map was dragged away, to show that pressing it will jump back.
 */
@Composable
private fun MyPositionButton(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = PanelLight,
        shadowElevation = 4.dp,
        modifier = modifier.size(48.dp),
    ) {
        Canvas(modifier = Modifier.padding(12.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2
            val color = if (active) ButtonLavenderText else Navy
            val stroke = r * 0.18f
            drawCircle(color, radius = r * 0.62f, center = c, style = Stroke(width = stroke))
            if (active) drawCircle(color, radius = r * 0.3f, center = c)
            // Crosshair ticks
            drawLine(color, Offset(c.x, 0f), Offset(c.x, r * 0.38f), strokeWidth = stroke)
            drawLine(color, Offset(c.x, size.height), Offset(c.x, size.height - r * 0.38f), strokeWidth = stroke)
            drawLine(color, Offset(0f, c.y), Offset(r * 0.38f, c.y), strokeWidth = stroke)
            drawLine(color, Offset(size.width, c.y), Offset(size.width - r * 0.38f, c.y), strokeWidth = stroke)
        }
    }
}

@Composable
private fun ResultOverlay(state: GameUiState, onReplayClick: () -> Unit) {
    val ranking = state.room.ranking
    val myRank = state.myUserId?.let { state.room.rankOf(it) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Card {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    when {
                        myRank == 1 -> "You win!"
                        myRank != null -> "You finished ${ordinal(myRank)}"
                        ranking.isEmpty() -> "Game over"
                        else -> "${state.nameOf(ranking.first())} wins!"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                // Ranking in the order players reached the goal.
                ranking.forEachIndexed { i, userId ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        Text(
                            ordinal(i + 1),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(40.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(playerColor(state.colorOf(userId)), CircleShape),
                        )
                        Text(
                            state.nameOf(userId),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (userId == state.myUserId) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Replay goes back to the waiting room. Leaving is the system back button.
                PixelButton(
                    text = "Replay",
                    onClick = onReplayClick,
                    enabled = !state.replaying,
                    loading = state.replaying,
                    modifier = Modifier.width(180.dp),
                    height = 44.dp,
                    fontSizeSp = 20,
                )
            }
        }
    }
}

@Preview(device = LANDSCAPE_PREVIEW, showBackground = true)
@Composable
private fun GameScreenPreview() {
    val map = List(16) { y ->
        List(16) { x ->
            when {
                x == 7 && y == 8 -> 0x40 // goal
                (x == 4 && y in 3..6) || (y == 12 && x in 9..12) -> 0x10 // wall
                x == 10 && y == 4 -> 0x22 // breakable
                else -> 0
            }
        }
    }
    val room = RoomState(
        roomCode = "AB12CD",
        round = 3,
        phase = RoomPhase.Moving,
        map = map,
        players = mapOf(1L to Position(0, 0), 2L to Position(15, 0), 3L to Position(0, 15)),
        playerInfo = mapOf(1L to PlayerInfo("Jiseong", 0), 2L to PlayerInfo("Puang", 1), 3L to PlayerInfo("Mina", 2, connected = false)),
        blocks = mapOf(0 to Position(6, 6), 1 to Position(11, 10)),
        remainingBlockMoves = mapOf(1L to 2, 2L to 1, 3L to 2),
        actedUserIds = setOf(2L),
        moveDeadline = System.currentTimeMillis() + 24_000,
    )
    AppTheme {
        NightBackground {
        GameScreen(
            state = GameUiState(
                roomCode = "AB12CD",
                myUserId = 1L,
                room = room,
                loading = false,
                connection = ConnectionStatus.Connected,
                log = listOf(
                    LogEntry.Divider(3),
                    LogEntry.Message("Puang pushed a block left (1 left)", 1),
                ),
            ),
            onSwipe = { _, _ -> },
            onLeaveConfirm = {},
            onLeaveDismiss = {},
            onReplayClick = {},
        )
        }
    }
}
