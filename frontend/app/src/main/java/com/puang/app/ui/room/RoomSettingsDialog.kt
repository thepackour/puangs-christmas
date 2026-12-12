package com.puang.app.ui.room

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.puang.app.data.MapInfo
import com.puang.app.data.RoomSettings
import com.puang.app.ui.theme.AppTheme
import com.puang.app.ui.theme.LANDSCAPE_PREVIEW
import kotlin.math.roundToInt

private const val ROUND_TIME_STEP = 5

/**
 * Host-only dialog for the map, max players and round time.
 * Max players can't go below the number of players already in the room.
 */
@Composable
fun RoomSettingsDialog(
    current: RoomSettings,
    maps: List<MapInfo>,
    playerCount: Int,
    saving: Boolean,
    onSave: (maxPlayers: Int, roundTimeSeconds: Int, mapId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val minPlayers = maxOf(RoomSettings.MIN_PLAYERS, playerCount)
    var maxPlayers by remember { mutableIntStateOf(current.maxPlayers.coerceAtLeast(minPlayers)) }
    var roundTime by remember { mutableIntStateOf(current.roundTimeSeconds) }
    var mapId by remember { mutableStateOf(current.mapId) }

    // Custom dialog instead of AlertDialog: AlertDialog keeps the narrow platform width and
    // fixed bottom padding, which wastes space on the short landscape screen.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .widthIn(max = 720.dp),
        ) {
            Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp)) {
                Text("Room Settings", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                // Landscape: map picker on the left, numbers on the right, so the dialog fits the short height.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Map", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        MapPicker(maps = maps, selectedId = mapId, onSelect = { mapId = it })
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text("Max players", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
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

                        Spacer(Modifier.height(16.dp))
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
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onSave(maxPlayers, roundTime, mapId) }, enabled = !saving) {
                        Text(if (saving) "Saving..." else "Save")
                    }
                }
            }
        }
    }
}

/** One card per map: preview + name. The selected one gets a thick primary border. */
@Composable
private fun MapPicker(maps: List<MapInfo>, selectedId: String?, onSelect: (String) -> Unit) {
    if (maps.isEmpty()) {
        Text(
            text = "Loading maps...",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        maps.forEach { map ->
            val selected = map.id == selectedId
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(88.dp)
                    .clip(MaterialTheme.shapes.small)
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    )
                    .selectable(selected = selected, onClick = { onSelect(map.id) })
                    .padding(6.dp),
            ) {
                MapPreview(map.tiles, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(
                    text = map.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val previewMaps = listOf(
    MapInfo("map-01", "Practice", List(16) { y -> List(16) { x -> if (x == 6 && y == 6) 64 else if ((x + y) % 7 == 0) 16 else 0 } }),
    MapInfo("map-02", "Breakable Walls", List(16) { y -> List(16) { x -> if ((x * y) % 9 == 1) 34 else 0 } }),
)

@Preview(device = LANDSCAPE_PREVIEW)
@Composable
private fun RoomSettingsDialogPreview() {
    AppTheme {
        RoomSettingsDialog(
            RoomSettings(mapId = "map-01"), previewMaps, playerCount = 2, saving = false,
            onSave = { _, _, _ -> }, onDismiss = {},
        )
    }
}
