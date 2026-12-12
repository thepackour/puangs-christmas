package com.puang.app.ui.lobby

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import com.puang.app.ui.theme.NightBackground
import com.puang.app.ui.theme.PixelButton
import com.puang.app.ui.theme.PixelButtonStyle
import com.puang.app.ui.theme.PixelImage

/**
 * Main screen, laid out like the designer's mockup: log out and "Signed in as" on the top left,
 * settings and profile on the top right, the title logo, then Create Room / Join Room.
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

    Box(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconImage(R.drawable.ic_logout, "Log out", onClick = onLogoutClick, enabled = !state.isLoading)
            Spacer(Modifier.width(10.dp))
            Text(
                "Signed in as [ ${state.nickname.orEmpty()} ]",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.weight(1f))
            IconImage(R.drawable.ic_settings, "Settings", onClick = comingSoon)
            Spacer(Modifier.width(16.dp))
            IconImage(R.drawable.ic_profile, "Profile", onClick = comingSoon)
        }

        Column(
            modifier = Modifier.align(Alignment.Center).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelImage(R.drawable.logo_title, "Puang's Christmess", modifier = Modifier.height(150.dp))
            PixelButton(
                text = "Create Room",
                onClick = onCreateRoomClick,
                enabled = !state.isLoading,
                loading = state.loading == LobbyAction.Create,
                height = 48.dp,
                modifier = Modifier.width(240.dp),
            )
            PixelButton(
                text = "Join Room",
                onClick = onJoinRoomClick,
                style = PixelButtonStyle.Lavender,
                enabled = !state.isLoading,
                height = 48.dp,
                modifier = Modifier.width(240.dp),
            )
            if (!state.showJoinDialog) {
                state.errorMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (state.showJoinDialog) {
        JoinRoomDialog(state, onRoomCodeChange, onJoinClick, onJoinDismiss)
    }
}

@Composable
private fun IconImage(resId: Int, description: String, onClick: () -> Unit, enabled: Boolean = true) {
    PixelImage(
        resId = resId,
        contentDescription = description,
        modifier = Modifier
            .size(32.dp)
            .clickable(enabled = enabled, onClick = onClick),
    )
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
        NightBackground {
            LobbyScreen(
                state = LobbyUiState(nickname = "Puang"),
                onCreateRoomClick = {}, onJoinRoomClick = {}, onRoomCodeChange = {}, onJoinClick = {},
                onJoinDismiss = {}, onLogoutClick = {},
            )
        }
    }
}
