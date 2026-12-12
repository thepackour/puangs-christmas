package com.puang.app.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.puang.app.data.Direction
import com.puang.app.data.realtime.PlayerInfo
import com.puang.app.data.realtime.Position
import com.puang.app.data.realtime.RoomPhase
import com.puang.app.data.realtime.RoomState
import com.puang.app.ui.room.ConnectionStatus
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.ButtonYellowBottom
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.NightBackground
import com.puang.app.ui.theme.NightBottom
import com.puang.app.ui.theme.playerColor
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * Stateless in-game UI (landscape). The map fills the screen behind everything;
 * the side panels sit on top with a background that fades toward the map.
 * Leaving is the system back button (with a confirm dialog), there is no X button.
 */
@Composable
fun GameScreen(
    state: GameUiState,
    onSwipe: (MoveTarget, Direction) -> Unit,
    onLeaveConfirm: () -> Unit,
    onLeaveDismiss: () -> Unit,
    onLeaveClick: () -> Unit,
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
    // Side panels fade from the night sky into the map. White text on them.
    val panelColor = NightBottom
    // Camera follows my character until the map is dragged.
    var followMe by rememberSaveable { mutableStateOf(true) }

    Box(modifier = modifier.fillMaxSize()) {
        GameBoard(
            state = state,
            followMe = followMe,
            onFollowMeChange = { followMe = it },
            onSwipe = onSwipe,
        )

        // Left: room, round, phase timer, players.
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(190.dp)
                .background(Brush.horizontalGradient(listOf(panelColor.copy(alpha = 0.9f), Color.Transparent)))
                .padding(start = 12.dp, top = 8.dp, end = 28.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "ROOM ${state.roomCode} · ROUND ${state.room.round.coerceAtLeast(1)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
            if (state.connection == ConnectionStatus.Reconnecting) {
                Text("Reconnecting…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            PhaseCard(state, serverNow)
            Text("PLAYERS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            state.playerIds.forEach { id -> PlayerStatusRow(state, id) }
        }

        // Right: how to move, my block moves, this round's log.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(200.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, panelColor.copy(alpha = 0.9f))))
                .padding(start = 28.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("HOW TO MOVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(
                "Drag your character to slide it.\nDrag a block to push it.\nPinch with two fingers to zoom.",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
            )
            Text(
                "Block moves left: ${state.myBlockMovesLeft}/${GameUiState.BLOCK_MOVES_PER_GAME}",
                style = MaterialTheme.typography.labelSmall,
            )
            HorizontalDivider()
            Text("THIS ROUND", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            RoundLog(state, modifier = Modifier.weight(1f))
            // Spot for a real chat later.
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Chat coming soon",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        state.errorMessage?.let { message ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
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
            ResultOverlay(state, onLeaveClick = onLeaveClick)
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
private fun PhaseCard(state: GameUiState, serverNow: Long) {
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
        phase == RoomPhase.Thinking -> "Plan your move"
        phase == RoomPhase.Moving && state.iActed -> "You moved. Waiting for others"
        phase == RoomPhase.Moving && state.sending -> "Sending…"
        phase == RoomPhase.Moving -> "Your move! Swipe now"
        else -> ""
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (seconds != null) {
                    Text("${seconds}s", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                }
            }
            if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
        }
    }
}

private fun secondsLeft(until: Long, now: Long): Int = ceil((until - now).coerceAtLeast(0) / 1000.0).toInt()

@Composable
private fun PlayerStatusRow(state: GameUiState, userId: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(playerColor(state.colorOf(userId)), CircleShape),
        )
        Text(
            state.nameOf(userId),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val acted = userId in state.room.actedUserIds
        Text(
            if (acted) "Moved" else "…",
            style = MaterialTheme.typography.labelSmall,
            color = if (acted) ButtonYellowBottom else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "▣${state.room.remainingBlockMoves[userId] ?: GameUiState.BLOCK_MOVES_PER_GAME}",
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun RoundLog(state: GameUiState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.log.size) {
        if (state.log.isNotEmpty()) listState.animateScrollToItem(state.log.lastIndex)
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(state.log) { entry ->
            when (entry) {
                is LogEntry.Divider -> Row(verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        " Round ${entry.round} ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }

                is LogEntry.Message -> Text(
                    entry.text,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = entry.colorIndex?.let { playerColor(it) } ?: Color.White,
                )
            }
        }
    }
}

@Composable
private fun ResultOverlay(state: GameUiState, onLeaveClick: () -> Unit) {
    val winners = state.room.winnerIds
    val iWon = state.myUserId != null && state.myUserId in winners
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
                        iWon -> "You win!"
                        winners.isEmpty() -> "Game over"
                        else -> "${winners.joinToString { state.nameOf(it) }} wins!"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (iWon) "You reached the goal first." else "Better luck next time.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                // "Back to room" comes once the server can reset a finished room.
                Button(onClick = onLeaveClick) { Text("Leave") }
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
        playerInfo = mapOf(1L to PlayerInfo("Jiseong", 0), 2L to PlayerInfo("Puang", 1), 3L to PlayerInfo("Mina", 2)),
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
            onLeaveClick = {},
        )
        }
    }
}
