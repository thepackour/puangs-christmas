package com.puang.domain.room.model;

import com.puang.domain.map.model.GameMap;
import com.puang.global.util.TileCodec;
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

    /** True if the player stands on a goal tile. */
    public boolean isOnGoal(Long userId) {
        RoomPlayer p = players.get(userId);
        return p != null && inBounds(p.x(), p.y()) && TileCodec.isGoal(map[p.y()][p.x()]);
    }
}
