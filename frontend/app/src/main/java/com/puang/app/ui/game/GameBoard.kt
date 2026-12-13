package com.puang.app.ui.game

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.puang.app.R
import com.puang.app.data.Direction
import com.puang.app.data.realtime.Position
import com.puang.app.ui.theme.ButtonFont
import com.puang.app.ui.theme.Navy
import com.puang.app.ui.theme.PuangSheet
import com.puang.app.ui.theme.characterSheet
import com.puang.app.ui.theme.drawPuang
import com.puang.app.ui.theme.playerColor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

// Tiles, blocks and Puang use the designer's asset files in res/drawable-nodpi (2026-12-13).
// The goal tile and the move arrows have no asset yet and are drawn in code (drawGoal(), MoveArrow).
// Each player slot has its own Puang sheet (characterSheet), and the ice shows 3 damage stages.
private val GoalColor = Color(0xFFFFC94D)
private val OtherColor = Color(0xFF9E9E9E)
private val PreviewColor = Color(0xFF6B62C9)

/**
 * Asset pixels per map cell: the floor tiles are 192×192, and every other asset is drawn
 * at the same scale so sizes match the design.
 */
private const val ASSET_CELL = 192f

/**
 * Where players' feet and tree trunks stand, as a fraction of the cell from its top:
 * halfway between the cell's middle (0.5) and its bottom edge (about 0.92).
 */
private const val STAND_Y = 0.71f

/** zIndex of the slide preview and arrows, above every map row. */
private const val OVERLAY_Z = 100f

/** Trees are drawn bigger than the other assets so they stand out over the cell above. */
private const val TREE_SCALE = 1.5f

/** Map sprites, loaded once per composition. */
private class MapSprites(
    val floorLight: ImageBitmap,
    val floorDark: ImageBitmap,
    val smallTree: ImageBitmap,
    val bigTree: ImageBitmap,
    val smallBush: ImageBitmap,
    val bigBush: ImageBitmap,
    /** Breakable ice: whole, cracked, about to break. */
    val iceWhole: ImageBitmap,
    val iceCracked: ImageBitmap,
    val iceBreaking: ImageBitmap,
)

/**
 * Where an asset stands, in asset pixels, measured from each image (not the image's own middle,
 * since shadows stick out to one side).
 * - Trees: the bottom of the trunk goes on [STAND_Y] of the cell; they can cover the cell above.
 * - Bushes, ice and the box: [x] goes on the middle of the cell and the image's bottom edge on the cell's bottom.
 */
private object Anchor {
    const val SMALL_TREE_X = 100f // tree_2.png, 180×192: trunk middle
    const val SMALL_TREE_Y = 183f // bottom of the trunk
    const val BIG_TREE_X = 96f // tree_1.png, 172×240
    const val BIG_TREE_Y = 227f
    const val SMALL_BUSH = 92f // bush_1.png, 184 wide
    const val BIG_BUSH = 180f // bush_2.png, 360 wide: goes on the line between its two cells
    const val ICE = 78f // ice_0..2.png, 160 wide
    const val BOX = 84f // box_red.png, 168 wide
}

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
                floorLight = ImageBitmap.imageResource(R.drawable.floor_1),
                floorDark = ImageBitmap.imageResource(R.drawable.floor_2),
                smallTree = ImageBitmap.imageResource(R.drawable.tree_2),
                bigTree = ImageBitmap.imageResource(R.drawable.tree_1),
                smallBush = ImageBitmap.imageResource(R.drawable.bush_1),
                bigBush = ImageBitmap.imageResource(R.drawable.bush_2),
                iceWhole = ImageBitmap.imageResource(R.drawable.ice_0),
                iceCracked = ImageBitmap.imageResource(R.drawable.ice_1),
                iceBreaking = ImageBitmap.imageResource(R.drawable.ice_2),
            )
            val map = state.room.map
            // Draw order: snow floor, then each row's objects and the players/blocks standing in
            // that row (zIndex = row), so things further down cover the taller sprites above them.
            Canvas(modifier = Modifier.fillMaxSize().zIndex(-1f)) {
                map.forEachIndexed { y, row ->
                    row.indices.forEach { x ->
                        drawFloor(x, y, Offset(origin.x + x * cell, origin.y + y * cell), cell, sprites)
                    }
                }
            }
            map.forEachIndexed { y, row ->
                Canvas(modifier = Modifier.fillMaxSize().zIndex(y.toFloat())) {
                    row.forEachIndexed { x, value ->
                        drawMapObject(value, Offset(origin.x + x * cell, origin.y + y * cell), cell, sprites)
                    }
                }
            }
            // Slide preview and arrows stay above everything.
            Canvas(modifier = Modifier.fillMaxSize().zIndex(OVERLAY_Z)) {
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
                        // Like "move(1/2)" over the block in the mockup: my block moves left.
                        label = if (state.iFinished || state.isGameOver) null
                        else "move(${state.myBlockMovesLeft}/${GameUiState.BLOCK_MOVES_PER_GAME})",
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp)
                            .zIndex(pos.y + 0.5f),
                    )
                }
            }
            state.playerIds.forEach { userId ->
                val pos = state.room.players[userId] ?: return@forEach
                // A player on the goal stays there faded: they are done and no longer block anyone.
                val finished = state.room.isFinished(userId)
                AnimatedCell(id = "player-$userId", pos = pos, origin = origin, cell = cell) { offset ->
                    PlayerToken(
                        pos = pos,
                        colorIndex = state.colorOf(userId),
                        isMe = userId == state.myUserId,
                        alpha = if (finished) 0.45f else 1f,
                        modifier = Modifier
                            .offset { offset() }
                            .size(cellDp)
                            .zIndex(pos.y + 0.5f),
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
                                .size(cellDp)
                                .zIndex(OVERLAY_Z),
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

/** How long one walking frame shows while a character moves (the slide itself takes 250 ms). */
private const val WALK_FRAME_MILLIS = 70L

/**
 * A player: the player's Puang (bow in the player's color) standing on a shadow in the same color.
 * Puang faces the way it last moved (front at the start) and walks while it slides.
 * The feet stand on [STAND_Y] of the cell and the body sticks out over the cell above. Drawn with [alpha] instead of an alpha
 * modifier, since a faded layer would cut off the part outside the cell.
 */
@Composable
private fun PlayerToken(
    pos: Position,
    colorIndex: Int,
    isMe: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val sheet = ImageBitmap.imageResource(characterSheet(colorIndex))
    var facing by remember { mutableStateOf(Direction.DOWN) }
    var column by remember { mutableIntStateOf(PuangSheet.STANDING) }
    var lastPos by remember { mutableStateOf(pos) }
    LaunchedEffect(pos) {
        val from = lastPos
        lastPos = pos
        if (from == pos) return@LaunchedEffect
        val dx = pos.x - from.x
        val dy = pos.y - from.y
        facing = if (abs(dx) >= abs(dy)) {
            if (dx > 0) Direction.RIGHT else Direction.LEFT
        } else {
            if (dy > 0) Direction.DOWN else Direction.UP
        }
        for (frame in PuangSheet.WALK_CYCLE) {
            column = frame
            delay(WALK_FRAME_MILLIS)
        }
        column = PuangSheet.STANDING
    }

    val color = playerColor(colorIndex)
    Canvas(modifier = modifier) {
        val cell = size.width
        val scale = cell / ASSET_CELL
        val centerX = cell / 2f
        // Feet a bit below the middle of the cell; the body covers the cell above.
        val feetY = cell * STAND_Y

        // Colored shadow under the feet, with a white ring on my own character.
        val shadowSize = Size(cell * 0.66f, cell * 0.22f)
        val shadowTopLeft = Offset(centerX - shadowSize.width / 2f, feetY - shadowSize.height / 2f)
        drawOval(color.copy(alpha = 0.75f * alpha), shadowTopLeft, shadowSize)
        if (isMe) {
            drawOval(Color.White.copy(alpha = alpha), shadowTopLeft, shadowSize, style = Stroke(width = 2.dp.toPx()))
        }

        drawPuang(sheet, facing, column, centerX, feetY, scale, alpha)

        if (isMe) {
            // Small marker over my own character's head.
            val w = cell * 0.3f
            val top = feetY - PuangSheet.FRAME_HEIGHT * scale - cell * 0.3f
            val path = Path().apply {
                moveTo(centerX - w / 2f, top)
                lineTo(centerX + w / 2f, top)
                lineTo(centerX, top + w * 0.8f)
                close()
            }
            drawPath(path, color.copy(alpha = alpha))
            drawPath(path, Color.White.copy(alpha = alpha), style = Stroke(width = 2f))
        }
    }
}

/** Navy of the "move(1/2)" text over the gift box in the in-game mockup. */
private val LabelNavy = Color(0xFF242546)

/** A movable block: the red gift box, with [label] (my block moves left) over it. */
@Composable
private fun BlockToken(dragging: Boolean, label: String?, modifier: Modifier = Modifier) {
    val box = ImageBitmap.imageResource(R.drawable.box_red)
    Box(modifier = modifier) {
        BlockSprite(box, dragging, Modifier.fillMaxSize())
        if (label != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cellDp = maxWidth
                // Readable even zoomed out, where a cell is only about 30 dp.
                val fontSize = with(LocalDensity.current) { (cellDp * 0.24f).coerceAtLeast(9.dp).toSp() }
                Text(
                    text = label,
                    softWrap = false,
                    style = TextStyle(
                        fontFamily = ButtonFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = fontSize,
                        color = LabelNavy,
                        shadow = Shadow(color = Color.White, offset = Offset(1.5f, 1.5f)),
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .wrapContentWidth(unbounded = true)
                        .offset(y = -cellDp * 0.3f),
                )
            }
        }
    }
}

@Composable
private fun BlockSprite(box: ImageBitmap, dragging: Boolean, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val cell = size.width
        drawAnchored(box, Anchor.BOX, Offset(cell / 2f, cell), cell)
        if (dragging) {
            drawRoundRect(
                color = PreviewColor,
                topLeft = Offset(2f, 2f),
                size = Size(cell - 4f, cell - 4f),
                cornerRadius = CornerRadius(cell * 0.12f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

/** Light and blue snow tiles in a checkerboard. The dotted cell lines are part of the tile images. */
private fun DrawScope.drawFloor(x: Int, y: Int, topLeft: Offset, cell: Float, sprites: MapSprites) {
    val image = if ((x + y) % 2 == 0) sprites.floorLight else sprites.floorDark
    // Round both edges, not the size, so neighboring tiles meet without gaps.
    val left = topLeft.x.roundToInt()
    val top = topLeft.y.roundToInt()
    drawImage(
        image = image,
        dstOffset = IntOffset(left, top),
        dstSize = IntSize((topLeft.x + cell).roundToInt() - left, (topLeft.y + cell).roundToInt() - top),
        filterQuality = FilterQuality.None,
    )
}

/**
 * Draws what stands on a cell. Sprites sit on the bottom of the cell and may stick out above it.
 * Wall low bits (2026-12-08 table): 0 small tree, 1 big tree, 2 small bush, 3/4 big bush left/right.
 */
private fun DrawScope.drawMapObject(value: Int, topLeft: Offset, cell: Float, sprites: MapSprites) {
    val low = value and 0x0F
    val ground = topLeft + Offset(cell / 2f, cell)
    val stand = topLeft + Offset(cell / 2f, cell * STAND_Y)
    when ((value shr 4) and 0x0F) {
        0 -> Unit
        1 -> when (low) {
            0 -> drawAnchored(sprites.smallTree, Anchor.SMALL_TREE_X, stand, cell, Anchor.SMALL_TREE_Y, TREE_SCALE)
            1 -> drawAnchored(sprites.bigTree, Anchor.BIG_TREE_X, stand, cell, Anchor.BIG_TREE_Y, TREE_SCALE)
            2 -> drawAnchored(sprites.smallBush, Anchor.SMALL_BUSH, ground, cell)
            // Big bush: one image over both cells, drawn from the left half on the line between them.
            3 -> drawAnchored(sprites.bigBush, Anchor.BIG_BUSH, topLeft + Offset(cell, cell), cell)
            4 -> Unit
            else -> drawAnchored(sprites.smallBush, Anchor.SMALL_BUSH, ground, cell)
        }
        // Breakable ice; low bits = hits left. More cracks as it wears down.
        2 -> drawAnchored(iceSprite(low, sprites), Anchor.ICE, ground, cell)
        4 -> drawGoal(topLeft, cell)
        else -> drawRect(OtherColor, topLeft + Offset(cell * 0.1f, cell * 0.1f), Size(cell * 0.8f, cell * 0.8f))
    }
}

/** 1 hit left: about to break. 2: cracked. 3 or more: whole. */
private fun iceSprite(hitsLeft: Int, sprites: MapSprites): ImageBitmap = when {
    hitsLeft <= 1 -> sprites.iceBreaking
    hitsLeft == 2 -> sprites.iceCracked
    else -> sprites.iceWhole
}

/**
 * Draws [bitmap] at the shared asset scale (times [sizeScale]) so that its point
 * ([anchorX], [anchorY]) in asset pixels lands on [ground]. [anchorY] defaults to the bottom edge.
 */
private fun DrawScope.drawAnchored(
    bitmap: ImageBitmap,
    anchorX: Float,
    ground: Offset,
    cell: Float,
    anchorY: Float = bitmap.height.toFloat(),
    sizeScale: Float = 1f,
    alpha: Float = 1f,
) {
    val scale = cell / ASSET_CELL * sizeScale
    val left = ground.x - anchorX * scale
    val top = ground.y - anchorY * scale
    val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
    drawImage(
        image = bitmap,
        dstOffset = dstOffset,
        dstSize = IntSize(
            (left + bitmap.width * scale).roundToInt() - dstOffset.x,
            (top + bitmap.height * scale).roundToInt() - dstOffset.y,
        ),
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
