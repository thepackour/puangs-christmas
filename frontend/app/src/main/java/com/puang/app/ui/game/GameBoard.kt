package com.puang.app.ui.game

import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.data.Direction
import com.puang.app.data.realtime.Position
import com.puang.app.ui.theme.Navy
import com.puang.app.ui.theme.PixelImage
import com.puang.app.ui.theme.SnowBlue
import com.puang.app.ui.theme.SnowLight
import com.puang.app.ui.theme.playerColor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Look taken from the designer's in-game mockup (2026-12-12). The sprites in res/drawable-nodpi
// were cut out of that mockup as stand-ins; replace those PNGs when the real asset files arrive.
// Swap points: drawMapObject() for tiles, PlayerToken, BlockToken and MoveArrow for the rest.
private val GridColor = Color.White.copy(alpha = 0.9f)
private val GoalColor = Color(0xFFFFC94D)
private val OtherColor = Color(0xFF9E9E9E)
private val PreviewColor = Color(0xFF6B62C9)

/** Map sprites, loaded once per composition. */
private class MapSprites(
    val tree: ImageBitmap,
    val bush: ImageBitmap,
    val ice: ImageBitmap,
)

/** Rows that fit the screen height at zoom 1 (the default view around my character). */
private const val VISIBLE_ROWS = 12f

/** 0.75 shows all 16 rows; 2 shows about 6. */
private const val MIN_ZOOM = 0.75f
private const val MAX_ZOOM = 2f

/** What the finger is dragging right now, and where it would stop. */
private data class SwipePreview(val target: MoveTarget, val direction: Direction, val path: List<Position>)

/**
 * The 16×16 map with players and blocks, seen through a camera.
 *
 * - The camera starts on my character, showing about [VISIBLE_ROWS] rows, and follows it while [followMe].
 * - One finger on my character or a block (during MOVE, if I haven't moved yet), then drag: shows the
 *   slide path; lifting sends it. Dragging back to the start cancels. The touch area is a bit bigger than a cell.
 * - Long press on my character or a block: arrows appear on its 4 sides while the finger is down.
 *   Dragging toward one highlights it, lifting sends that move (or nothing), and the arrows go away.
 * - One finger anywhere else drags the map. During THINK nothing can be moved, so dragging anywhere
 *   moves the map. Dragging stops following my character ([onFollowMeChange] false) until the
 *   "my position" button turns it back on.
 * - Two fingers: pinch to zoom and move the map.
 */
@Composable
fun GameBoard(
    state: GameUiState,
    followMe: Boolean,
    onFollowMeChange: (Boolean) -> Unit,
    onSwipe: (MoveTarget, Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    // Map point (in cells) shown at the middle of the screen. Starts on the map's middle until I'm placed.
    var camera by remember { mutableStateOf(Offset(GameUiState.MAP_SIZE / 2f, GameUiState.MAP_SIZE / 2f)) }
    var preview by remember { mutableStateOf<SwipePreview?>(null) }
    // Target whose arrows are shown: set by a long press, cleared when the finger lifts.
    var arrows by remember { mutableStateOf<MoveTarget?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestOnSwipe by rememberUpdatedState(onSwipe)
    val latestOnFollowMeChange by rememberUpdatedState(onFollowMeChange)

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val mapSize = state.room.map.size.takeIf { it > 0 } ?: GameUiState.MAP_SIZE
        // About VISIBLE_ROWS rows fit the screen height at zoom 1.
        val baseCell = min(width, height) / VISIBLE_ROWS
        val cell = baseCell * zoom
        val screenCenter = Offset(width / 2f, height / 2f)
        val origin = screenCenter - camera * cell

        val latestCell by rememberUpdatedState(cell)
        val latestBaseCell by rememberUpdatedState(baseCell)
        val latestSize by rememberUpdatedState(Size(width, height))
        val latestMapSize by rememberUpdatedState(mapSize)

        // Follow my character: glide the camera to it whenever it moves (or following is turned back on).
        val me = state.myPosition
        LaunchedEffect(followMe, me) {
            if (!followMe || me == null) return@LaunchedEffect
            val start = camera
            val target = clampCamera(Offset(me.x + 0.5f, me.y + 0.5f), latestMapSize)
            animate(0f, 1f, animationSpec = tween(durationMillis = 300)) { t, _ ->
                camera = start + (target - start) * t
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val s = latestState
                        // Screen point -> map cell (in cells, not rounded).
                        val cellPos = (down.position - latestSize.center) / latestCell + camera
                        val target = if (s.canAct(s.room.serverNow())) findTarget(s, cellPos) else null

                        var total = Offset.Zero
                        var multiTouch = false
                        var panning = false
                        var pinchPan = Offset.Zero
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
                                val newZoom = (zoom * event.calculateZoom()).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                val newCell = latestBaseCell * newZoom
                                val panChange = event.calculatePan()
                                pinchPan += panChange
                                // Only zooming keeps following; a real two-finger move frees the camera.
                                if (pinchPan.getDistance() > viewConfiguration.touchSlop) latestOnFollowMeChange(false)
                                zoom = newZoom
                                camera = clampCamera(camera - panChange / newCell, latestMapSize)
                                event.changes.forEach { it.consume() }
                            } else if (!multiTouch && target != null) {
                                val change = pressed.first()
                                total += change.positionChange()
                                change.consume()
                                val threshold = max(viewConfiguration.touchSlop * 2f, latestCell * 0.4f)
                                val dir = swipeDirection(total, threshold)
                                preview = dir?.let { SwipePreview(target, it, previewPath(latestState, target, it)) }
                            } else if (!multiTouch) {
                                // Empty space (or THINK time): drag the map.
                                val change = pressed.first()
                                val delta = change.positionChange()
                                total += delta
                                if (!panning && total.getDistance() > viewConfiguration.touchSlop) {
                                    panning = true
                                    latestOnFollowMeChange(false)
                                }
                                if (panning) {
                                    camera = clampCamera(camera - delta / latestCell, latestMapSize)
                                    change.consume()
                                }
                            }
                        }

                        val dir = preview?.direction
                        if (!multiTouch && target != null && dir != null) latestOnSwipe(target, dir)
                        // Letting go hides the arrows and the preview.
                        preview = null
                        arrows = null
                    }
                },
        ) {
            val sprites = MapSprites(
                tree = ImageBitmap.imageResource(R.drawable.sprite_tree),
                bush = ImageBitmap.imageResource(R.drawable.sprite_bush),
                ice = ImageBitmap.imageResource(R.drawable.sprite_ice),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val map = state.room.map
                // Snow floor first, then objects row by row so lower rows overlap the ones above.
                map.forEachIndexed { y, row ->
                    row.indices.forEach { x -> drawFloor(x, y, Offset(origin.x + x * cell, origin.y + y * cell), cell) }
                }
                map.forEachIndexed { y, row ->
                    row.forEachIndexed { x, value ->
                        drawMapObject(value, Offset(origin.x + x * cell, origin.y + y * cell), cell, sprites)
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
                        cellDp = cellDp,
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp),
                    )
                }
            }
            state.playerIds.forEach { userId ->
                val pos = state.room.players[userId] ?: return@forEach
                // A player on the goal stays there faded: they are done and no longer block anyone.
                val finished = state.room.isFinished(userId)
                AnimatedCell(id = "player-$userId", pos = pos, origin = origin, cell = cell) { offset ->
                    PlayerToken(
                        colorIndex = state.colorOf(userId),
                        isMe = userId == state.myUserId,
                        cellDp = cellDp,
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp)
                            .alpha(if (finished) 0.45f else 1f),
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

/**
 * Keeps the screen center inside the map. Any cell, even one on the edge,
 * can sit in the middle of the screen; the area past the edge is just empty.
 */
private fun clampCamera(camera: Offset, mapSize: Int): Offset {
    val map = mapSize.toFloat()
    return Offset(camera.x.coerceIn(0f, map), camera.y.coerceIn(0f, map))
}

/**
 * Animates a token from its old cell to [pos] and hands its pixel offset to [content].
 * The animation runs in cells, so moving the camera moves the token at once.
 */
@Composable
private fun AnimatedCell(
    id: String,
    pos: Position,
    origin: Offset,
    cell: Float,
    content: @Composable (() -> IntOffset) -> Unit,
) {
    key(id) {
        val animated by animateOffsetAsState(
            Offset(pos.x.toFloat(), pos.y.toFloat()),
            animationSpec = tween(durationMillis = 250),
            label = id,
        )
        content { IntOffset((origin.x + animated.x * cell).roundToInt(), (origin.y + animated.y * cell).roundToInt()) }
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

/**
 * A player: the Puang sprite standing on a shadow in the player's color, so 4 players tell apart.
 * The sprite is taller than a cell and sticks out above it, like in the mockup.
 */
@Composable
private fun PlayerToken(colorIndex: Int, isMe: Boolean, cellDp: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Colored shadow under the feet.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = cellDp * 0.8f, height = cellDp * 0.26f)
                .background(playerColor(colorIndex).copy(alpha = 0.75f), CircleShape)
                .border(if (isMe) 2.dp else 0.dp, Color.White, CircleShape),
        )
        PixelImage(
            resId = R.drawable.sprite_puang,
            contentDescription = null,
            modifier = Modifier
                .offset(y = -cellDp * 0.24f)
                .requiredSize(width = cellDp * 1.05f, height = cellDp * 1.42f),
        )
        if (isMe) {
            // Small marker over my own character.
            Canvas(
                modifier = Modifier
                    .offset(y = -cellDp * 1.05f)
                    .requiredSize(cellDp * 0.3f),
            ) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2, size.height * 0.8f)
                    close()
                }
                drawPath(path, playerColor(colorIndex))
                drawPath(path, Color.White, style = Stroke(width = 2f))
            }
        }
    }
}

/** A movable block: the gift box sprite. */
@Composable
private fun BlockToken(dragging: Boolean, cellDp: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        PixelImage(
            resId = R.drawable.sprite_gift,
            contentDescription = null,
            modifier = Modifier
                .offset(y = -cellDp * 0.06f)
                .requiredSize(width = cellDp * 0.9f, height = cellDp * 0.98f)
                .then(if (dragging) Modifier.border(2.dp, PreviewColor, RoundedCornerShape(4.dp)) else Modifier),
        )
    }
}

/** Checkerboard snow with dotted white lines between cells, like the mockup. */
private fun DrawScope.drawFloor(x: Int, y: Int, topLeft: Offset, cell: Float) {
    drawRect(if ((x + y) % 2 == 0) SnowLight else SnowBlue, topLeft, Size(cell, cell))
    val dash = PathEffect.dashPathEffect(floatArrayOf(cell * 0.04f, cell * 0.04f))
    val w = max(1f, cell * 0.02f)
    drawLine(GridColor, topLeft, topLeft + Offset(cell, 0f), strokeWidth = w, pathEffect = dash)
    drawLine(GridColor, topLeft, topLeft + Offset(0f, cell), strokeWidth = w, pathEffect = dash)
}

/**
 * Draws what stands on a cell. Sprites sit on the bottom of the cell and may stick out above it.
 * Wall low bits (2026-12-08 table): 0 small tree, 1 big tree, 2 small bush, 3/4 big bush left/right.
 */
private fun DrawScope.drawMapObject(value: Int, topLeft: Offset, cell: Float, sprites: MapSprites) {
    val low = value and 0x0F
    when ((value shr 4) and 0x0F) {
        0 -> Unit
        1 -> when (low) {
            0 -> drawSprite(sprites.tree, topLeft, cell, widthCells = 1.2f)
            1 -> drawSprite(sprites.tree, topLeft, cell, widthCells = 1.55f)
            2 -> drawSprite(sprites.bush, topLeft, cell, widthCells = 1.05f)
            // Big bush: two bushes across both cells, drawn once from the left half.
            3 -> {
                drawSprite(sprites.bush, topLeft, cell, widthCells = 1.15f, shiftCells = 0.1f)
                drawSprite(sprites.bush, topLeft + Offset(cell, 0f), cell, widthCells = 1.15f, shiftCells = -0.1f)
            }
            4 -> Unit
            else -> drawSprite(sprites.bush, topLeft, cell, widthCells = 1.05f)
        }
        // Cracked ice; fainter when it is about to break (low bits = durability).
        2 -> drawSprite(sprites.ice, topLeft, cell, widthCells = 0.92f, alpha = if (low <= 1) 0.7f else 1f)
        4 -> drawGoal(topLeft, cell)
        else -> drawRect(OtherColor, topLeft + Offset(cell * 0.1f, cell * 0.1f), Size(cell * 0.8f, cell * 0.8f))
    }
}

private fun DrawScope.drawSprite(
    bitmap: ImageBitmap,
    cellTopLeft: Offset,
    cell: Float,
    widthCells: Float,
    shiftCells: Float = 0f,
    alpha: Float = 1f,
) {
    val w = cell * widthCells
    val h = w * bitmap.height / bitmap.width
    val left = cellTopLeft.x + (cell - w) / 2f + cell * shiftCells
    val top = cellTopLeft.y + cell - h + cell * 0.04f
    drawImage(
        image = bitmap,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.None,
    )
}

/** Goal tile: no design yet, so a golden star on a glowing cell. */
private fun DrawScope.drawGoal(topLeft: Offset, cell: Float) {
    val center = topLeft + Offset(cell / 2, cell / 2)
    drawCircle(GoalColor.copy(alpha = 0.35f), radius = cell * 0.48f, center = center)
    val star = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) cell * 0.36f else cell * 0.15f
        val angle = Math.toRadians(-90.0 + i * 36.0)
        val p = center + Offset((r * cos(angle)).toFloat(), (r * sin(angle)).toFloat())
        if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
    }
    star.close()
    drawPath(star, GoalColor)
    drawPath(star, Navy, style = Stroke(width = max(1.5f, cell * 0.04f)))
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
    val racing = room.players.filterKeys { !room.isFinished(it) }.values
    val occupied = (racing + room.blocks.values).toSet() - from
    return previewSlide(room.map, from, dir, occupied)
}
