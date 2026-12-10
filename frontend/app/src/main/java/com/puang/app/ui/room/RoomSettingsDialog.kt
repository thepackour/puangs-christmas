package com.puang.app.ui.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.puang.app.data.RoomSettings
import com.puang.app.ui.theme.AppTheme
import kotlin.math.roundToInt

private const val ROUND_TIME_STEP = 5

/**
 * Host-only dialog for max players and round time.
 * Max players can't go below the number of players already in the room.
 */
@Composable
fun RoomSettingsDialog(
    current: RoomSettings,
    playerCount: Int,
    saving: Boolean,
    onSave: (maxPlayers: Int, roundTimeSeconds: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val minPlayers = maxOf(RoomSettings.MIN_PLAYERS, playerCount)
    var maxPlayers by remember { mutableIntStateOf(current.maxPlayers.coerceAtLeast(minPlayers)) }
    var roundTime by remember { mutableIntStateOf(current.roundTimeSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Room Settings") },
        text = {
            Column {
                Text("Max players", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(onClick = { maxPlayers-- }, enabled = maxPlayers > minPlayers) { Text("-") }
                    Text(
                        text = "$maxPlayers",
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(56.dp),
                    )
                    OutlinedButton(
                        onClick = { maxPlayers++ },
                        enabled = maxPlayers < RoomSettings.MAX_PLAYERS,
                    ) { Text("+") }
                }

                Spacer(Modifier.height(24.dp))
                Text("Round time: ${roundTime}s", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = roundTime.toFloat(),
                    onValueChange = { roundTime = (it / ROUND_TIME_STEP).roundToInt() * ROUND_TIME_STEP },
                    valueRange = RoomSettings.MIN_ROUND_TIME.toFloat()..RoomSettings.MAX_ROUND_TIME.toFloat(),
                    steps = (RoomSettings.MAX_ROUND_TIME - RoomSettings.MIN_ROUND_TIME) / ROUND_TIME_STEP - 1,
                )
                Text(
                    text = "Time each player has to move in a round, after 5 seconds of thinking time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(maxPlayers, roundTime) }, enabled = !saving) {
                Text(if (saving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Preview
@Composable
private fun RoomSettingsDialogPreview() {
    AppTheme {
        RoomSettingsDialog(RoomSettings(), playerCount = 2, saving = false, onSave = { _, _ -> }, onDismiss = {})
    }
}
