package com.puang.domain.room.model;


import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.Builder;
import lombok.Getter;

@Getter
public class GameRoom {

    public static final int MAP_SIZE = 16;

    private final String code;
    /**
     * Tiles indexed as map[y][x]. Each byte: high 4 bits = tile type, low 4 bits = value.
     * <ul>
     *   <li>0000 0000 empty tile</li>
     *   <li>0001 xxxx wall (unbreakable). xxxx = shape:
     *       0000 small tree, 0001 big tree, 0010 small bush,
     *       0011 big bush (left half), 0100 big bush (right half)</li>
     *   <li>0010 xxxx breakable wall</li>
     *   <li>0011 xxxx movable block (unused; movable blocks are kept in {@link #movableBlocks})</li>
     *   <li>0100 xxxx goal tile</li>
     * </ul>
     */
    private final byte[][] map;
    private final Map<Long, RoomPlayer> players;
    private final List<MovableBlock> movableBlocks;
    private int round;

    @Builder
    public GameRoom(String code, byte[][] map) {
        this.code = code;
        this.map = (map != null) ? map : new byte[MAP_SIZE][MAP_SIZE];
        this.players = new ConcurrentHashMap<>();
        this.movableBlocks = new CopyOnWriteArrayList<>();
        this.round = 1;
    }

    public void nextRound() {
        this.round++;
    }

    public void addPlayer(RoomPlayer player) {
        this.players.put(player.userId(), player);
    }

    public void removePlayer(Long userId) {
        this.players.remove(userId);
    }

    /**
     * In-memory player state inside a room (userId, position, score, etc.).
     * Adjust fields as your team finalizes game rules.
     */
    public record RoomPlayer(
            Long userId,
            int x,
            int y
    ) {}

    /**
     * In-memory movable block state (e.g., color blocks on the 16x16 map).
     */
    public record MovableBlock(
            int x,
            int y,
            byte colorId
    ) {}
}
