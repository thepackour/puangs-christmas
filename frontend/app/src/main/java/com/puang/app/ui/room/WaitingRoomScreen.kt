package com.puang.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.puang.app.R
import com.puang.app.data.RoomPlayer
import com.puang.app.data.RoomSettings
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.OfflineGray
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.PixelButton
import com.puang.app.ui.theme.PixelButtonStyle
import com.puang.app.ui.theme.PixelFont
import com.puang.app.ui.theme.PixelImage
import com.puang.app.ui.theme.playerColor

/**
 * Stateless waiting room UI: room code, settings, player list and ready/start/leave buttons.
 * Plain Material3 for now; swap in the designer's assets later.
 */
@Composable
fun WaitingRoomScreen(
    state: WaitingRoomUiState,
    onReadyClick: () -> Unit,
    onStartClick: () -> Unit,
    onLeaveClick: () -> Unit,
    onEditSettingsClick: () -> Unit,
    onSaveSettings: (maxPlayers: Int, roundTimeSeconds: Int, mapId: String?) -> Unit,
    onDismissSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Landscape: room info and buttons on the left, player list on the right.
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
        ) {
            if (state.connection != ConnectionStatus.Connected) {
                ConnectionBanner(state.connection)
                Spacer(Modifier.height(8.dp))
            }
            RoomCodeCard(state.roomCode)
            Spacer(Modifier.height(12.dp))
            SettingsRow(state, onEditClick = onEditSettingsClick)
            Spacer(Modifier.weight(1f))
            BottomButtons(state, onReadyClick, onStartClick, onLeaveClick)
        }

        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight(),
        ) {
            Text(
                text = "Players (${state.players.size}/${state.settings.maxPlayers})",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(state.players, key = { it.userId }) { player ->
                    PlayerRow(player, isMe = player.userId == state.myUserId)
                }
                items(state.emptySlots) { EmptySlotRow() }
            }

            state.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    if (state.showSettingsDialog) {
        RoomSettingsDialog(
            current = state.settings,
            maps = state.maps,
            playerCount = state.players.size,
            saving = state.loading == RoomAction.Settings,
            onSave = onSaveSettings,
            onDismiss = onDismissSettings,
        )
    }
}

@Composable
private fun ConnectionBanner(status: ConnectionStatus) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (status == ConnectionStatus.Connecting) "Connecting..." else "Reconnecting...",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun RoomCodeCard(code: String) {
    @Suppress("DEPRECATION") // LocalClipboard needs a suspend call; this is enough for plain text.
    val clipboard = LocalClipboardManager.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Room code", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = code,
                    fontFamily = PixelFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    letterSpacing = 4.sp,
                )
            }
            TextButton(onClick = { clipboard.setText(AnnotatedString(code)) }) { Text("Copy") }
        }
    }
}

/** Current map (small preview + name) and settings. Everyone sees it; only the host can edit. */
@Composable
private fun SettingsRow(state: WaitingRoomUiState, onEditClick: () -> Unit) {
    val settings = state.settings
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        state.currentMap?.let { map ->
            MapPreview(map.tiles, modifier = Modifier.size(56.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = settings.mapName ?: "Blank map",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "Max ${settings.maxPlayers} players · ${settings.roundTimeSeconds}s per round",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.isHost) {
            PixelButton(
                text = "Settings",
                onClick = onEditClick,
                style = PixelButtonStyle.Lavender,
                height = 36.dp,
                fontSizeSp = 16,
                modifier = Modifier.width(110.dp),
            )
        }
    }
}

@Composable
private fun PlayerRow(player: RoomPlayer, isMe: Boolean) {
    val color = playerColor(player.colorIndex)
    Surface(
        shape = MaterialTheme.shapes.medium,
        tonalElevation = if (isMe) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, color.copy(alpha = 0.6f), MaterialTheme.shapes.medium),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Puang on a circle in the player's color (same look as on the game map).
            // Faded while the player's app is disconnected.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .alpha(if (player.connected) 1f else 0.4f)
                    .background(color.copy(alpha = 0.8f), CircleShape),
            ) {
                PixelImage(R.drawable.sprite_puang, contentDescription = null, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = (player.nickname ?: "Player #${player.userId}") + if (isMe) " (You)" else "",
                style = MaterialTheme.typography.bodyLarge,
                color = if (player.connected) Color.Unspecified else OfflineGray,
                fontWeight = if (isMe) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StatusLabel(player)
        }
    }
}

@Composable
private fun StatusLabel(player: RoomPlayer) {
    val (text, color) = when {
        player.host -> "Host" to MaterialTheme.colorScheme.primary
        player.ready -> "Ready" to MaterialTheme.colorScheme.tertiary
        else -> "Not ready" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text = text, color = color, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun EmptySlotRow() {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = "Waiting for player...",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Leave on the left, Ready/Start on the right, side by side to save height in landscape. */
@Composable
private fun BottomButtons(
    state: WaitingRoomUiState,
    onReadyClick: () -> Unit,
    onStartClick: () -> Unit,
    onLeaveClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (state.isHost && !state.everyoneReady) {
            Text(
                text = "Waiting for everyone to be ready",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(bottom = 6.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PixelButton(
                text = "Leave Room",
                onClick = onLeaveClick,
                style = PixelButtonStyle.Lavender,
                enabled = state.loading != RoomAction.Leave,
                loading = state.loading == RoomAction.Leave,
                height = 52.dp,
                fontSizeSp = 20,
                modifier = Modifier.weight(1f),
            )
            if (state.isHost) {
                PixelButton(
                    text = "Start Game",
                    onClick = onStartClick,
                    enabled = state.canStart,
                    loading = state.loading == RoomAction.Start,
                    height = 52.dp,
                    fontSizeSp = 20,
                    modifier = Modifier.weight(1.4f),
                )
            } else {
                PixelButton(
                    text = if (state.isReady) "Cancel Ready" else "Ready",
                    onClick = onReadyClick,
                    enabled = state.loading == null && state.me != null,
                    loading = state.loading == RoomAction.Ready,
                    height = 52.dp,
                    fontSizeSp = 20,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }
}

private val previewPlayers = listOf(
    RoomPlayer(1, "puang", colorIndex = 0, host = true),
    RoomPlayer(2, "rudolph", colorIndex = 1, ready = true),
    RoomPlayer(3, "snowman", colorIndex = 2, connected = false),
)

@Preview(showBackground = true, name = "Host", device = LANDSCAPE_PREVIEW)
@Composable
private fun WaitingRoomHostPreview() {
    AppTheme {
        WaitingRoomScreen(
            state = WaitingRoomUiState(
                roomCode = "AB12CD", myUserId = 1, hostId = 1,
                settings = RoomSettings(mapId = "map-01", mapName = "Practice"),
                players = previewPlayers, connection = ConnectionStatus.Connected,
            ),
            onReadyClick = {}, onStartClick = {}, onLeaveClick = {},
            onEditSettingsClick = {}, onSaveSettings = { _, _, _ -> }, onDismissSettings = {},
        )
    }
}

@Preview(showBackground = true, name = "Guest, reconnecting", device = LANDSCAPE_PREVIEW)
@Composable
private fun WaitingRoomGuestPreview() {
    AppTheme {
        WaitingRoomScreen(
            state = WaitingRoomUiState(
                roomCode = "AB12CD", myUserId = 2, hostId = 1,
                players = previewPlayers, connection = ConnectionStatus.Reconnecting,
            ),
            onReadyClick = {}, onStartClick = {}, onLeaveClick = {},
            onEditSettingsClick = {}, onSaveSettings = { _, _, _ -> }, onDismissSettings = {},
        )
    }
}
