package com.puang.app.ui.room

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.data.MapInfo
import com.puang.app.data.RoomPlayer
import com.puang.app.data.RoomSettings
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.ButtonLavenderText
import com.puang.app.ui.theme.DesignButton
import com.puang.app.ui.theme.DesignScope
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.DesignText
import com.puang.app.ui.theme.ErrorRed
import com.puang.app.ui.theme.FormPanelColor
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.Navy
import com.puang.app.ui.theme.OfflineGray
import com.puang.app.ui.theme.PixelButton
import com.puang.app.ui.theme.PlaceholderColor
import com.puang.app.ui.theme.PuangAvatar

/** Round time changes by this many seconds per arrow tap. */
private const val ROUND_TIME_STEP = 5

/** Mockup positions (room_com.png), in mockup pixels. The panels and empty boxes are part of the background. */
private const val MEMBER_X = 661f
private val MEMBER_Y = floatArrayOf(324f, 453f, 581f, 710f)
private const val MEMBER_W = 599f
private const val MEMBER_H = 103f

/** Tops of the Round Time, Map and Max Player rows' arrows; the value box is a bit lower. */
private val SETTING_Y = floatArrayOf(356f, 552f, 745f)

/**
 * Stateless waiting room UI, laid out like the room mockup: leave and room code (with copy) on the
 * left, members in the middle, room settings on the right and START GAME at the bottom.
 * Only the host sees the settings arrows; guests get a Ready button where START GAME is.
 */
@Composable
fun WaitingRoomScreen(
    state: WaitingRoomUiState,
    onReadyClick: () -> Unit,
    onStartClick: () -> Unit,
    onLeaveClick: () -> Unit,
    onChangeSettings: (maxPlayers: Int, roundTimeSeconds: Int, mapId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION") // LocalClipboard needs a suspend call; this is enough for plain text.
    val clipboard = LocalClipboardManager.current

    DesignScreen(background = R.drawable.bg_room, modifier = modifier) {
        DesignButton(
            R.drawable.ic_exit, x = 41f, y = 42f,
            contentDescription = "Leave room",
            onClick = onLeaveClick,
            enabled = state.loading != RoomAction.Leave,
        )

        // Room code in the box under "Room code", copy button beside it.
        DesignText(state.roomCode, x = 39f, y = 250f, w = 386f, h = 103f, size = 60f, color = Navy)
        DesignButton(
            R.drawable.btn_copy, x = 434f, y = 237f,
            contentDescription = "Copy room code",
            onClick = {
                clipboard.setText(AnnotatedString(state.roomCode))
                Toast.makeText(context, "Room code copied", Toast.LENGTH_SHORT).show()
            },
        )
        if (state.connection != ConnectionStatus.Connected) {
            DesignText(
                if (state.connection == ConnectionStatus.Connecting) "Connecting..." else "Reconnecting...",
                x = 39f, y = 380f, w = 500f, h = 50f, size = 32f, align = TextAlign.Start,
            )
        }

        // Members: "(n/max)" next to the people icon, then one box per slot.
        DesignText(
            "(${state.players.size}/${state.settings.maxPlayers})",
            x = 747f, y = 224f, w = 300f, h = 54f, size = 44f, align = TextAlign.Start,
        )
        MEMBER_Y.forEachIndexed { slot, y ->
            val player = state.players.getOrNull(slot)
            when {
                player != null -> MemberRow(player, isMe = player.userId == state.myUserId, y = y)
                slot < state.settings.maxPlayers ->
                    DesignText("Waiting for player...", MEMBER_X, y, MEMBER_W, MEMBER_H, size = 36f, color = PlaceholderColor)
                // Beyond max players: the box is dimmed.
                else -> Box(
                    modifier = Modifier
                        .place(MEMBER_X, y, MEMBER_W, MEMBER_H)
                        .background(FormPanelColor.copy(alpha = 0.7f), CutCornerShape(px(16f))),
                )
            }
        }

        SettingsPanel(state, onChangeSettings)

        // START GAME for the host, Ready / Cancel for everyone else.
        if (state.isHost) {
            DesignButton(
                R.drawable.btn_start_game, x = 670f, y = 899f,
                contentDescription = "Start game",
                onClick = onStartClick,
                enabled = state.canStart,
            )
            // Right of the snowflake drawn in the background (x 1305-1350) and left of the fence and lamp art.
            if (state.loading == RoomAction.Start) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.place(1385f, 932f, 56f, 56f))
            } else if (!state.everyoneReady) {
                DesignText(
                    "Not everyone is ready",
                    x = 1385f, y = 932f, w = 400f, h = 56f, size = 30f, align = TextAlign.Start,
                )
            }
        } else {
            PixelButton(
                text = if (state.isReady) "CANCEL READY" else "READY",
                onClick = onReadyClick,
                enabled = state.loading == null && state.me != null,
                loading = state.loading == RoomAction.Ready,
                height = px(148f),
                fontSizeSp = textSize(60f).value.toInt(),
                modifier = Modifier.place(693f, 903f, 534f, 148f),
            )
        }

        state.errorMessage?.let { message ->
            DesignText(message, x = 460f, y = 12f, w = 1000f, h = 56f, size = 32f, color = ErrorRed)
        }
    }
}

/** One member: their Puang, nickname ("(You)" for me) and Host / Ready / Not ready. Gray while offline. */
@Composable
private fun DesignScope.MemberRow(player: RoomPlayer, isMe: Boolean, y: Float) {
    PuangAvatar(
        colorIndex = player.colorIndex,
        modifier = Modifier
            .place(MEMBER_X + 30f, y + 8f, 80f, 87f)
            .alpha(if (player.connected) 1f else 0.4f),
    )
    DesignText(
        (player.nickname ?: "Player #${player.userId}") + if (isMe) " (You)" else "",
        x = MEMBER_X + 125f, y = y, w = 300f, h = MEMBER_H, size = 38f,
        color = if (player.connected) Navy else OfflineGray,
        align = TextAlign.Start,
    )
    val (status, color) = when {
        player.host -> "Host" to ButtonLavenderText
        player.ready -> "Ready" to ReadyGreen
        else -> "Not ready" to PlaceholderColor
    }
    DesignText(status, x = MEMBER_X + 400f, y = y, w = 165f, h = MEMBER_H, size = 32f, color = color, align = TextAlign.End)
}

private val ReadyGreen = Color(0xFF4FA36B)

/**
 * Values in the Room Setting boxes. The host gets ◀ ▶ arrows that save the change right away;
 * an arrow fades out at the end of its range.
 */
@Composable
private fun DesignScope.SettingsPanel(
    state: WaitingRoomUiState,
    onChange: (maxPlayers: Int, roundTimeSeconds: Int, mapId: String?) -> Unit,
) {
    val s = state.settings
    val maps: List<MapInfo> = state.maps
    val mapIndex = maps.indexOfFirst { it.id == s.mapId }

    SettingRow(
        row = 0,
        value = "${s.roundTimeSeconds}s",
        state = state,
        canDecrease = s.roundTimeSeconds > RoomSettings.MIN_ROUND_TIME,
        canIncrease = s.roundTimeSeconds < RoomSettings.MAX_ROUND_TIME,
        onDecrease = {
            onChange(s.maxPlayers, (s.roundTimeSeconds - ROUND_TIME_STEP).coerceAtLeast(RoomSettings.MIN_ROUND_TIME), s.mapId)
        },
        onIncrease = {
            onChange(s.maxPlayers, (s.roundTimeSeconds + ROUND_TIME_STEP).coerceAtMost(RoomSettings.MAX_ROUND_TIME), s.mapId)
        },
    )
    // Maps go round: ▶ on the last map comes back to the first.
    SettingRow(
        row = 1,
        value = s.mapName ?: "Blank",
        state = state,
        canDecrease = maps.size > 1,
        canIncrease = maps.size > 1,
        onDecrease = { onChange(s.maxPlayers, s.roundTimeSeconds, maps[(mapIndex - 1).mod(maps.size)].id) },
        onIncrease = { onChange(s.maxPlayers, s.roundTimeSeconds, maps[(mapIndex + 1).mod(maps.size)].id) },
    )
    SettingRow(
        row = 2,
        value = "${s.maxPlayers}",
        state = state,
        canDecrease = s.maxPlayers > state.lowestMaxPlayers,
        canIncrease = s.maxPlayers < RoomSettings.MAX_PLAYERS,
        onDecrease = { onChange(s.maxPlayers - 1, s.roundTimeSeconds, s.mapId) },
        onIncrease = { onChange(s.maxPlayers + 1, s.roundTimeSeconds, s.mapId) },
    )
}

@Composable
private fun DesignScope.SettingRow(
    row: Int,
    value: String,
    state: WaitingRoomUiState,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val top = SETTING_Y[row]
    DesignText(value, x = 1505f, y = top + 16f, w = 240f, h = 72f, size = 36f)
    if (state.isHost) {
        DesignButton(
            R.drawable.ic_arrow_left, x = 1437f, y = top,
            contentDescription = "Less",
            onClick = onDecrease,
            enabled = state.canEditSettings && canDecrease,
        )
        DesignButton(
            R.drawable.ic_arrow_right, x = 1745f, y = top,
            contentDescription = "More",
            onClick = onIncrease,
            enabled = state.canEditSettings && canIncrease,
        )
    }
}

private val previewPlayers = listOf(
    RoomPlayer(1, "puang", colorIndex = 0, host = true),
    RoomPlayer(2, "rudolph", colorIndex = 1, ready = true),
    RoomPlayer(3, "snowman", colorIndex = 2, connected = false),
)

@Preview(name = "Host", device = LANDSCAPE_PREVIEW)
@Composable
private fun WaitingRoomHostPreview() {
    AppTheme {
        WaitingRoomScreen(
            state = WaitingRoomUiState(
                roomCode = "AB12CD", myUserId = 1, hostId = 1,
                settings = RoomSettings(mapId = "map-01", mapName = "Practice"),
                players = previewPlayers, connection = ConnectionStatus.Connected,
            ),
            onReadyClick = {}, onStartClick = {}, onLeaveClick = {}, onChangeSettings = { _, _, _ -> },
        )
    }
}

@Preview(name = "Guest, reconnecting", device = LANDSCAPE_PREVIEW)
@Composable
private fun WaitingRoomGuestPreview() {
    AppTheme {
        WaitingRoomScreen(
            state = WaitingRoomUiState(
                roomCode = "AB12CD", myUserId = 2, hostId = 1,
                settings = RoomSettings(maxPlayers = 3),
                players = previewPlayers, connection = ConnectionStatus.Reconnecting,
            ),
            onReadyClick = {}, onStartClick = {}, onLeaveClick = {}, onChangeSettings = { _, _, _ -> },
        )
    }
}
