package com.puang.app.ui.game

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.puang.app.data.Direction
import com.puang.app.data.realtime.Position
import com.puang.app.ui.theme.playerColor
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Placeholder look until the designer's map, character and block assets arrive.
// Asset swap points: drawTile() for tiles, PlayerToken and BlockToken for sprites.
private val EmptyColor = Color(0xFFEDE7D9)
private val GridColor = Color(0x14000000)
private val WallColor = Color(0xFF2E7D32)
private val BreakableColor = Color(0xFF8D6E63)
private val GoalColor = Color(0xFFFFC107)
private val OtherColor = Color(0xFF9E9E9E)
private val BlockColor = Color(0xFFFF8A65)
private val PreviewColor = Color(0xFF3949AB)

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 2f

/** What the finger is dragging right now, and where it would stop. */
private data class SwipePreview(val target: MoveTarget, val direction: Direction, val path: List<Position>)

/**
 * The 16×16 map with players and blocks.
 *
 * - One finger on my character or a block, then drag: shows the slide path; lifting sends it.
 *   Dragging back to the start cancels. The touch area is a bit bigger than the cell.
 * - Long press on my character or a block: arrows appear on its 4 sides while the finger is down.
 *   Dragging toward one highlights it, lifting sends that move (or nothing), and the arrows go away.
 * - Two fingers: pinch to zoom (1×–2×) and move the map. Zooming all the way out shows the whole map.
 */
@Composable
fun GameBoard(
    state: GameUiState,
    onSwipe: (MoveTarget, Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember { mutableFloatStateOf(MIN_ZOOM) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var preview by remember { mutableStateOf<SwipePreview?>(null) }
    // Target whose arrows are shown: set by a long press, cleared when the finger lifts.
    var arrows by remember { mutableStateOf<MoveTarget?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestOnSwipe by rememberUpdatedState(onSwipe)

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val mapSize = state.room.map.size.takeIf { it > 0 } ?: GameUiState.MAP_SIZE
        val side = min(width, height)
        val cell = side / mapSize
        val origin = Offset((width - side) / 2f, (height - side) / 2f)
        val center = Offset(width / 2f, height / 2f)

        val latestCell by rememberUpdatedState(cell)
        val latestOrigin by rememberUpdatedState(origin)
        val latestSide by rememberUpdatedState(side)
        val latestCenter by rememberUpdatedState(center)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val s = latestState
                        // Screen point -> map cell (in cells, not rounded), undoing zoom and pan.
                        val local = latestCenter + (down.position - latestCenter - pan) / scale
                        val cellPos = (local - latestOrigin) / latestCell
                        val target = if (s.canAct(s.room.serverNow())) findTarget(s, cellPos) else null

                        var total = Offset.Zero
                        var multiTouch = false
                        val longPressMillis = viewConfiguration.longPressTimeoutMillis
                        while (true) {
                            // Holding still on a target long enough shows the arrows around it.
                            val waitingForLongPress = target != null && arrows == null && !multiTouch &&
                                total.getDistance() < viewConfiguration.touchSlop
                            val event = if (waitingForLongPress) {
                                val elapsed = currentEvent.changes.first().uptimeMillis - down.uptimeMillis
                                withTimeoutOrNull((longPressMillis - elapsed).coerceAtLeast(0L)) { awaitPointerEvent() }
                            } else {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                arrows = target
                                continue
                            }
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                // Pinch zoom and two-finger move. Cancels any swipe in progress.
                                multiTouch = true
                                preview = null
                                arrows = null
                                val newScale = (scale * event.calculateZoom()).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                val maxPan = latestSide * (newScale - 1f) / 2f
                                val moved = pan + event.calculatePan()
                                scale = newScale
                                pan = Offset(moved.x.coerceIn(-maxPan, maxPan), moved.y.coerceIn(-maxPan, maxPan))
                                event.changes.forEach { it.consume() }
                            } else if (!multiTouch && target != null) {
                                val change = pressed.first()
                                total += change.positionChange()
                                change.consume()
                                val threshold = max(viewConfiguration.touchSlop * 2f, latestCell * scale * 0.4f)
                                val dir = swipeDirection(total, threshold)
                                preview = dir?.let { SwipePreview(target, it, previewPath(latestState, target, it)) }
                            }
                        }

                        val dir = preview?.direction
                        if (!multiTouch && target != null && dir != null) latestOnSwipe(target, dir)
                        // Letting go hides the arrows and the preview.
                        preview = null
                        arrows = null
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = pan.x
                    translationY = pan.y
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                state.room.map.forEachIndexed { y, row ->
                    row.forEachIndexed { x, value ->
                        drawTile(value, Offset(origin.x + x * cell, origin.y + y * cell), cell)
                    }
                }
                // Slide preview: dots on the path, a ring on the stop cell.
                preview?.let { p ->
                    p.path.forEachIndexed { i, pos ->
                        val c = Offset(origin.x + (pos.x + 0.5f) * cell, origin.y + (pos.y + 0.5f) * cell)
                        if (i == p.path.lastIndex) {
                            drawRoundRect(
                                color = PreviewColor,
                                topLeft = Offset(origin.x + pos.x * cell + 2f, origin.y + pos.y * cell + 2f),
                                size = Size(cell - 4f, cell - 4f),
                                cornerRadius = CornerRadius(cell * 0.2f),
                                style = Stroke(width = cell * 0.1f),
                            )
                        } else {
                            drawCircle(PreviewColor.copy(alpha = 0.6f), radius = cell * 0.12f, center = c)
                        }
                    }
                }
            }

            val cellDp = with(LocalDensity.current) { cell.toDp() }
            state.room.blocks.forEach { (id, pos) ->
                AnimatedCell(id = "block-$id", pos = pos, origin = origin, cell = cell) { offset ->
                    BlockToken(
                        dragging = (preview?.target as? MoveTarget.Block)?.id == id,
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp),
                    )
                }
            }
            state.playerIds.forEach { userId ->
                val pos = state.room.players[userId] ?: return@forEach
                AnimatedCell(id = "player-$userId", pos = pos, origin = origin, cell = cell) { offset ->
                    PlayerToken(
                        colorIndex = state.colorOf(userId),
                        label = state.room.playerInfo[userId]?.nickname?.take(1)?.uppercase() ?: "?",
                        isMe = userId == state.myUserId,
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp),
                    )
                }
            }
            arrows?.let { target ->
                val from = when (target) {
                    MoveTarget.Me -> state.myPosition
                    is MoveTarget.Block -> state.room.blocks[target.id]
                }
                if (from != null) {
                    Direction.entries.forEach { dir ->
                        val pos = Position(from.x + dir.dx, from.y + dir.dy)
                        if (pos.x !in 0 until mapSize || pos.y !in 0 until mapSize) return@forEach
                        val canSlide = previewPath(state, target, dir).isNotEmpty()
                        MoveArrow(
                            direction = dir,
                            selected = preview?.direction == dir,
                            enabled = canSlide,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (origin.x + pos.x * cell).roundToInt(),
                                        (origin.y + pos.y * cell).roundToInt(),
                                    )
                                }
                                .size(cellDp),
                        )
                    }
                }
            }
        }
    }
}

/** Animates a token from its old cell to [pos] and hands its pixel offset to [content]. */
@Composable
private fun AnimatedCell(
    id: String,
    pos: Position,
    origin: Offset,
    cell: Float,
    content: @Composable (() -> IntOffset) -> Unit,
) {
    key(id) {
        val target = Offset(origin.x + pos.x * cell, origin.y + pos.y * cell)
        val animated by animateOffsetAsState(target, animationSpec = tween(durationMillis = 250), label = id)
        content { IntOffset(animated.x.roundToInt(), animated.y.roundToInt()) }
    }
}

/**
 * Arrow shown next to a long-pressed character or block.
 * Placeholder drawing: swap for the designer's arrow asset here (rotate one image by [direction]).
 * [enabled] is false when nothing can slide that way; [selected] while the finger points at it.
 */
@Composable
private fun MoveArrow(direction: Direction, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val color = when {
        selected -> PreviewColor
        enabled -> Color.White
        else -> Color.White.copy(alpha = 0.35f)
    }
    val rotation = when (direction) {
        Direction.UP -> 0f
        Direction.RIGHT -> 90f
        Direction.DOWN -> 180f
        Direction.LEFT -> 270f
    }
    Canvas(modifier = modifier.graphicsLayer { rotationZ = rotation }) {
        val w = size.width
        val h = size.height
        drawCircle(Color.Black.copy(alpha = if (enabled) 0.35f else 0.15f), radius = w * 0.42f)
        val triangle = Path().apply {
            moveTo(w * 0.5f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.62f)
            lineTo(w * 0.22f, h * 0.62f)
            close()
        }
        drawPath(triangle, color)
    }
}

@Composable
private fun PlayerToken(colorIndex: Int, label: String, isMe: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val size = if (isMe) 0.9f else 0.78f
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize(size)
                .background(playerColor(colorIndex), CircleShape)
                .border(if (isMe) 2.dp else 1.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val fontSize = with(LocalDensity.current) { (maxHeight * 0.55f).toSp() }
            Text(label, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BlockToken(dragging: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.84f)
                .background(BlockColor, RoundedCornerShape(20))
                .border(if (dragging) 2.dp else 1.dp, if (dragging) PreviewColor else Color(0x66000000), RoundedCornerShape(20)),
        )
    }
}

private fun DrawScope.drawTile(value: Int, topLeft: Offset, cell: Float) {
    drawRect(EmptyColor, topLeft, Size(cell, cell))
    val inset = cell * 0.06f
    val inner = Size(cell - inset * 2, cell - inset * 2)
    val innerTopLeft = topLeft + Offset(inset, inset)
    when ((value shr 4) and 0x0F) {
        0 -> Unit
        1 -> drawRoundRect(WallColor, innerTopLeft, inner, CornerRadius(cell * 0.15f))
        2 -> {
            // Fainter as the wall gets weaker (lower 4 bits = durability).
            val durability = (value and 0x0F).coerceIn(1, 4)
            drawRoundRect(BreakableColor.copy(alpha = 0.4f + 0.15f * durability), innerTopLeft, inner, CornerRadius(cell * 0.1f))
        }
        4 -> {
            drawRect(GoalColor, topLeft, Size(cell, cell))
            drawCircle(Color.White, radius = cell * 0.18f, center = topLeft + Offset(cell / 2, cell / 2))
        }
        else -> drawRect(OtherColor, innerTopLeft, inner)
    }
    drawRect(GridColor, topLeft, Size(cell, cell), style = Stroke(width = 1f))
}

/** My character if the touch is within about a cell of it, else the nearest block close enough. */
private fun findTarget(state: GameUiState, cellPos: Offset): MoveTarget? {
    fun distance(p: Position) = hypot(cellPos.x - (p.x + 0.5f), cellPos.y - (p.y + 0.5f))
    state.myPosition?.let { if (distance(it) <= 1.0f) return MoveTarget.Me }
    if (state.myBlockMovesLeft <= 0) return null
    return state.room.blocks
        .map { (id, pos) -> id to distance(pos) }
        .filter { it.second <= 0.8f }
        .minByOrNull { it.second }
        ?.let { MoveTarget.Block(it.first) }
}

private fun swipeDirection(drag: Offset, threshold: Float): Direction? {
    if (hypot(drag.x, drag.y) < threshold) return null
    return if (abs(drag.x) > abs(drag.y)) {
        if (drag.x > 0) Direction.RIGHT else Direction.LEFT
    } else {
        if (drag.y > 0) Direction.DOWN else Direction.UP
    }
}

private fun previewPath(state: GameUiState, target: MoveTarget, dir: Direction): List<Position> {
    val room = state.room
    val from = when (target) {
        MoveTarget.Me -> state.myPosition
        is MoveTarget.Block -> room.blocks[target.id]
    } ?: return emptyList()
    val occupied = (room.players.values + room.blocks.values).toSet() - from
    return previewSlide(room.map, from, dir, occupied)
}
