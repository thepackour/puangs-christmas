package com.puang.domain.room.model;

import com.puang.domain.map.model.GameMap;
import com.puang.global.util.TileCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.Getter;

/**
 * What is on the 16x16 map: tiles, player positions and movable blocks.
 * Change it only while holding {@code synchronized (room)} on the owning {@link GameRoom}.
 */
@Getter
public class Board {

    public static final int SIZE = 16;

    /** tiles[y][x], see {@link TileCodec}. Replaced when the host picks another map. */
    private byte[][] map;
    /** Start positions of slots 0-3 from the map file; empty means the four corners. */
    private List<GameMap.Point> spawns = List.of();
    /** userId -> position. */
    private final Map<Long, RoomPlayer> players = new ConcurrentHashMap<>();
    private final List<MovableBlock> movableBlocks = new CopyOnWriteArrayList<>();
    /**
     * Players who reached the goal, in arrival order (index 0 is 1st place).
     * They stay on their goal cell but no longer block anyone and are not drawn on the map.
     */
    private final List<Long> finishOrder = new CopyOnWriteArrayList<>();

    public Board(byte[][] map) {
        this.map = (map != null) ? map : new byte[SIZE][SIZE];
    }

    /**
     * Switches to a premade map: copies its tiles, puts its movable blocks on the board
     * and uses its spawn points. Players are not moved; call {@link #placeAtSpawn} for each.
     */
    public void loadMap(GameMap gameMap) {
        this.map = gameMap.copyTiles();
        this.spawns = List.copyOf(gameMap.spawns());
        movableBlocks.clear();
        gameMap.movableBlocks().forEach(b -> movableBlocks.add(new MovableBlock(b.x(), b.y(), (byte) 0)));
    }

    public RoomPlayer getPlayer(Long userId) {
        return players.get(userId);
    }

    /** Adds a player or replaces their position. */
    public void putPlayer(RoomPlayer player) {
        players.put(player.userId(), player);
    }

    public void removePlayer(Long userId) {
        players.remove(userId);
        finishOrder.remove(userId);
    }

    /** Records that a player reached the goal. Returns their rank, 1 for the first. */
    public int markFinished(Long userId) {
        if (!finishOrder.contains(userId)) {
            finishOrder.add(userId);
        }
        return finishOrder.indexOf(userId) + 1;
    }

    public boolean isFinished(Long userId) {
        return finishOrder.contains(userId);
    }

    /** Forgets every arrival, for a new game. */
    public void clearFinished() {
        finishOrder.clear();
    }

    /** Puts a player on the spawn corner of their slot. */
    public void placeAtSpawn(Long userId, int slot) {
        int[] spawn = spawnOf(slot);
        putPlayer(new RoomPlayer(userId, spawn[0], spawn[1]));
    }

    /**
     * Spawn point of a slot. Uses the map file's spawns when the map has them,
     * otherwise the corners: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right.
     */
    public int[] spawnOf(int slot) {
        if (slot >= 0 && slot < spawns.size()) {
            GameMap.Point p = spawns.get(slot);
            return new int[]{p.x(), p.y()};
        }
        int last = map.length - 1;
        return switch (slot % 4) {
            case 0 -> new int[]{0, 0};
            case 1 -> new int[]{last, 0};
            case 2 -> new int[]{0, last};
            default -> new int[]{last, last};
        };
    }

    public boolean inBounds(int x, int y) {
        return y >= 0 && y < map.length && x >= 0 && x < map[y].length;
    }

    /** Tile at (x, y). Outside the map counts as a wall. */
    public byte tileAt(int x, int y) {
        return inBounds(x, y) ? map[y][x] : TileCodec.of(TileCodec.WALL, 0);
    }

    public void setTile(int x, int y, byte tile) {
        map[y][x] = tile;
    }

    /** The movable block with this id (its index), or null. */
    public MovableBlock getBlock(int blockId) {
        return (blockId >= 0 && blockId < movableBlocks.size()) ? movableBlocks.get(blockId) : null;
    }

    /** Moves a block to (x, y), keeping its id and color. */
    public void moveBlock(int blockId, int x, int y) {
        MovableBlock b = movableBlocks.get(blockId);
        movableBlocks.set(blockId, new MovableBlock(x, y, b.colorId()));
    }

    /** True if a player still in the race or a movable block stands on (x, y). */
    public boolean isOccupied(int x, int y) {
        for (RoomPlayer p : players.values()) {
            if (p.x() == x && p.y() == y && !finishOrder.contains(p.userId())) {
                return true;
            }
        }
        for (MovableBlock b : movableBlocks) {
            if (b.x() == x && b.y() == y) {
                return true;
            }
        }
        return false;
    }

    /**
     * Slides something from (x, y) in {@code dir} until it runs into something, Ricochet-style.
     * Ported from the feat/#12 move code (Djarahi), now on the room's 16x16 map.
     * <ul>
     *   <li>Empty and goal tiles are passed through. A goal only counts if the slide stops on it.</li>
     *   <li>Walls (0001), movable-block tiles (0011), the map edge, players and movable blocks stop it
     *       on the cell before. Players who already finished do not.</li>
     *   <li>A breakable wall (0010) also stops it on the cell before and loses 1 durability;
     *       at 0 it becomes empty. This changes the map.</li>
     * </ul>
     * Does not move anything itself except the breakable wall damage; the caller updates the
     * position of the player or block.
     */
    public SlideResult slide(int x, int y, Direction dir) {
        List<SlideResult.Cell> path = new ArrayList<>();
        int curX = x;
        int curY = y;
        SlideResult.TileHit hit = null;
        // A slide can't be longer than the map; the limit only guards against a bad map.
        for (int step = 0; step < SIZE * SIZE; step++) {
            int nextX = curX + dir.dx;
            int nextY = curY + dir.dy;
            if (!inBounds(nextX, nextY) || isOccupied(nextX, nextY)) {
                break;
            }
            byte tile = map[nextY][nextX];
            if (TileCodec.isBreakable(tile)) {
                int durability = TileCodec.valueOf(tile) - 1;
                byte after = durability <= 0 ? TileCodec.of(TileCodec.EMPTY, 0) : TileCodec.of(TileCodec.BREAKABLE, durability);
                setTile(nextX, nextY, after);
                hit = new SlideResult.TileHit(nextX, nextY, after & 0xFF);
                break;
            }
            if (!TileCodec.isEmpty(tile) && !TileCodec.isGoal(tile)) {
                break; // wall, movable-block tile or anything unknown
            }
            curX = nextX;
            curY = nextY;
            path.add(new SlideResult.Cell(curX, curY));
        }
        return new SlideResult(List.copyOf(path), curX, curY, hit);
    }

    /** True if the player stands on a goal tile. */
    public boolean isOnGoal(Long userId) {
        RoomPlayer p = players.get(userId);
        return p != null && inBounds(p.x(), p.y()) && TileCodec.isGoal(map[p.y()][p.x()]);
    }
}
