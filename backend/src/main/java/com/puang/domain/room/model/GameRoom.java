package com.puang.domain.room.model;


import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.Builder;
import lombok.Getter;

@Getter
public class GameRoom {

    public static final int MAP_SIZE = 32;

    private final String code;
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
     * In-memory movable block state (e.g., color blocks on the 32x32 map).
     */
    public record MovableBlock(
            int x,
            int y,
            byte colorId
    ) {}
}
