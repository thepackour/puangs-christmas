package com.puang.domain.room.model;


import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.Builder;
import lombok.Getter;

/**
 * One game room in memory.
 * Lobby methods (join, leave, ready, settings, start) are called under {@code synchronized (room)}
 * from RoomService, so they do not lock by themselves.
 */
@Getter
public class GameRoom {

    public static final int MAP_SIZE = 16;
    /**
     * Player slots. A slot gives both the color (colorIndex) and the spawn corner,
     * and a player keeps it until they leave. Also the max players of a room.
     */
    public static final int COLOR_COUNT = 4;

    private final String code;
    private final byte[][] map;
    /** In-game positions. Kept separate from {@link #members} so game logic stays unchanged. */
    private final Map<Long, RoomPlayer> players;
    /** Lobby info (nickname, color, ready), in join order. */
    private final Map<Long, RoomMember> members;
    private final List<MovableBlock> movableBlocks;
    private int round;
    private RoomStatus status;
    private Long hostId;
    private RoomSettings settings;

    @Builder
    public GameRoom(String code, byte[][] map, RoomSettings settings) {
        this.code = code;
        this.map = (map != null) ? map : new byte[MAP_SIZE][MAP_SIZE];
        this.players = new ConcurrentHashMap<>();
        this.members = new LinkedHashMap<>();
        this.movableBlocks = new CopyOnWriteArrayList<>();
        this.round = 1;
        this.status = RoomStatus.WAITING;
        this.settings = (settings != null) ? settings : RoomSettings.DEFAULT;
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

    public boolean isMember(Long userId) {
        return members.containsKey(userId);
    }

    public boolean isHost(Long userId) {
        return userId != null && userId.equals(hostId);
    }

    public boolean isFull() {
        return members.size() >= settings.maxPlayers();
    }

    /** Members in join order, safe to iterate outside the lock. */
    public List<RoomMember> getMemberList() {
        return new ArrayList<>(members.values());
    }

    /**
     * Adds a member in the lowest free slot (color and spawn corner). The first member becomes the host.
     */
    public RoomMember join(Long userId, String nickname) {
        RoomMember member = new RoomMember(userId, nickname, nextFreeColor(), false);
        members.put(userId, member);
        int[] spawn = spawnOf(member.colorIndex());
        players.put(userId, new RoomPlayer(userId, spawn[0], spawn[1]));
        if (hostId == null) {
            hostId = userId;
        }
        return member;
    }

    /** Removes a member. If the host left, the member who joined earliest becomes the new host. */
    public void leave(Long userId) {
        members.remove(userId);
        players.remove(userId);
        if (userId.equals(hostId)) {
            hostId = members.isEmpty() ? null : members.keySet().iterator().next();
            // The new host does not need to be ready.
            if (hostId != null) {
                setReady(hostId, false);
            }
        }
    }

    public void setReady(Long userId, boolean ready) {
        members.computeIfPresent(userId, (id, m) -> m.withReady(ready));
    }

    /** True when every member except the host pressed ready. */
    public boolean allGuestsReady() {
        return members.values().stream()
                .filter(m -> !m.userId().equals(hostId))
                .allMatch(RoomMember::ready);
    }

    public void changeSettings(RoomSettings settings) {
        this.settings = settings;
    }

    public void start() {
        this.status = RoomStatus.PLAYING;
        members.replaceAll((id, m) -> m.withReady(false));
    }

    public void end() {
        this.status = RoomStatus.ENDED;
    }

    /**
     * Spawn corner of a slot: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right.
     * TODO: read spawn points from the premade map if maps get their own.
     */
    public int[] spawnOf(int slot) {
        int last = map.length - 1;
        return switch (slot % 4) {
            case 0 -> new int[]{0, 0};
            case 1 -> new int[]{last, 0};
            case 2 -> new int[]{0, last};
            default -> new int[]{last, last};
        };
    }

    private int nextFreeColor() {
        boolean[] used = new boolean[COLOR_COUNT];
        for (RoomMember m : members.values()) {
            if (m.colorIndex() < COLOR_COUNT) {
                used[m.colorIndex()] = true;
            }
        }
        for (int i = 0; i < COLOR_COUNT; i++) {
            if (!used[i]) {
                return i;
            }
        }
        return members.size() % COLOR_COUNT;
    }

    public enum RoomStatus {
        /** In the waiting room. Players can join, ready up and change settings. */
        WAITING,
        PLAYING,
        ENDED
    }

    /**
     * Room settings chosen by the host.
     *
     * @param maxPlayers       2 to {@link #MAX_PLAYERS_LIMIT} (4, one per map corner)
     * @param roundTimeSeconds time limit of one round in seconds (moves only, the thinking time is extra)
     */
    public record RoomSettings(int maxPlayers, int roundTimeSeconds) {
        public static final int MIN_PLAYERS_LIMIT = 2;
        public static final int MAX_PLAYERS_LIMIT = COLOR_COUNT;
        public static final int MIN_ROUND_TIME = 10;
        public static final int MAX_ROUND_TIME = 120;
        public static final RoomSettings DEFAULT = new RoomSettings(4, 30);
    }

    /** Lobby info of one member. {@code colorIndex} is 0 to {@link #COLOR_COUNT} - 1. */
    public record RoomMember(Long userId, String nickname, int colorIndex, boolean ready) {
        public RoomMember withReady(boolean ready) {
            return new RoomMember(userId, nickname, colorIndex, ready);
        }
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
