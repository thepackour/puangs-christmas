package com.puang.app.ui.lobby

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.DesignButton
import com.puang.app.ui.theme.DesignImage
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.DesignText
import com.puang.app.ui.theme.ErrorRed
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.PixelButton

/**
 * Main screen, laid out like the main mockup (creatmain_com.png): log out and "Signed in as" on the
 * top left, settings and profile on the top right, the title logo, then Create Room / Join Room.
 * "Join Room" opens a small dialog for the room code.
 */
@Composable
fun LobbyScreen(
    state: LobbyUiState,
    onCreateRoomClick: () -> Unit,
    onJoinRoomClick: () -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onJoinClick: () -> Unit,
    onJoinDismiss: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Settings and profile screens don't exist yet.
    val comingSoon = { Toast.makeText(context, "Coming soon", Toast.LENGTH_SHORT).show() }

    DesignScreen(background = R.drawable.bg_menu, modifier = modifier) {
        // Top bar
        DesignButton(R.drawable.ic_exit, x = 41f, y = 42f, contentDescription = "Log out", onClick = onLogoutClick, enabled = !state.isLoading)
        DesignText(
            "Signed in as [ ${state.nickname.orEmpty()} ]",
            x = 155f, y = 55f, w = 1000f, h = 60f, size = 40f, align = TextAlign.Start,
        )
        DesignButton(R.drawable.ic_settings, x = 1677f, y = 43f, contentDescription = "Settings", onClick = comingSoon)
        DesignButton(R.drawable.ic_profile, x = 1804f, y = 50f, contentDescription = "Profile", onClick = comingSoon)

        DesignImage(R.drawable.logo_title, x = 404f, y = 130f, contentDescription = "Puang's Christmess")
        DesignButton(
            R.drawable.btn_create_room, x = 693f, y = 627f,
            contentDescription = "Create Room",
            onClick = onCreateRoomClick,
            enabled = !state.isLoading,
        )
        if (state.loading == LobbyAction.Create) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.place(1250f, 676f, 50f, 50f))
        }
        DesignButton(
            R.drawable.btn_join_room, x = 693f, y = 796f,
            contentDescription = "Join Room",
            onClick = onJoinRoomClick,
            enabled = !state.isLoading,
        )
        if (!state.showJoinDialog) {
            state.errorMessage?.let { message ->
                DesignText(message, x = 360f, y = 960f, w = 1200f, h = 50f, size = 32f, color = ErrorRed)
            }
        }
    }

    if (state.showJoinDialog) {
        JoinRoomDialog(state, onRoomCodeChange, onJoinClick, onJoinDismiss)
    }
}

@Composable
private fun JoinRoomDialog(
    state: LobbyUiState,
    onRoomCodeChange: (String) -> Unit,
    onJoinClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Room") },
        text = {
            Column {
                OutlinedTextField(
                    value = state.roomCode,
                    onValueChange = onRoomCodeChange,
                    label = { Text("Room code") },
                    placeholder = { Text("AB12CD") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { if (state.canJoin) onJoinClick() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.errorMessage?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            PixelButton(
                text = "Join",
                onClick = onJoinClick,
                enabled = state.canJoin,
                loading = state.loading == LobbyAction.Join,
                height = 40.dp,
                fontSizeSp = 18,
                modifier = Modifier.width(110.dp),
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Preview(name = "Lobby", device = LANDSCAPE_PREVIEW)
@Composable
private fun LobbyScreenPreview() {
    AppTheme {
        LobbyScreen(
            state = LobbyUiState(nickname = "Puang"),
            onCreateRoomClick = {}, onJoinRoomClick = {}, onRoomCodeChange = {}, onJoinClick = {},
            onJoinDismiss = {}, onLogoutClick = {},
        )
    }
}
