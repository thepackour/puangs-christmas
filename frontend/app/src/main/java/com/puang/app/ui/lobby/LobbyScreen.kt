package com.puang.app.ui.lobby

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW

/**
 * Stateless lobby UI: create a room or join one with a room code.
 * Buttons are plain Material3 for now; swap them for the designer's assets later.
 */
@Composable
fun LobbyScreen(
    state: LobbyUiState,
    onCreateRoomClick: () -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onJoinClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Landscape: title and log out on the left half, room actions on the right half.
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Puang's Christmess",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onLogoutClick, enabled = !state.isLoading) {
                Text("Log out")
            }
        }
        Spacer(Modifier.width(32.dp))
        // Scrollable so the code field stays reachable when the keyboard is open.
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 400.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Button(
                onClick = onCreateRoomClick,
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                ButtonContent("Create Room", loading = state.loading == LobbyAction.Create)
            }

            Spacer(Modifier.height(16.dp))
            OrDivider()
            Spacer(Modifier.height(16.dp))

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
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onJoinClick,
                enabled = state.canJoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                ButtonContent("Join", loading = state.loading == LobbyAction.Join)
            }

            state.errorMessage?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ButtonContent(text: String, loading: Boolean) {
    if (loading) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    } else {
        Text(text)
    }
}

@Composable
private fun OrDivider() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = "or",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

@Preview(showBackground = true, name = "Lobby", device = LANDSCAPE_PREVIEW)
@Composable
private fun LobbyScreenPreview() {
    AppTheme {
        LobbyScreen(
            state = LobbyUiState(roomCode = "AB12", errorMessage = "Room not found. Check the code."),
            onCreateRoomClick = {}, onRoomCodeChange = {}, onJoinClick = {}, onLogoutClick = {},
        )
    }
}
