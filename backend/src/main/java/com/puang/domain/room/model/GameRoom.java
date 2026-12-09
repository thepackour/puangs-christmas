package com.puang.domain.room.model;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.AccessLevel;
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
    /** How many times one player can move a movable block in one game. */
    public static final int BLOCK_MOVES_PER_PLAYER = 2;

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

    // ---- Round state (only used while PLAYING). Changed under synchronized (room) by RoundService. ----
    /** Epoch millis when the thinking time of the current round ends and actions are accepted. */
    private long thinkingEndsAt;
    /** Epoch millis when the current round ends even if not everyone has acted. */
    private long moveDeadline;
    /** Players who already used their one action in the current round. */
    @Getter(AccessLevel.NONE)
    private final Set<Long> actedThisRound = new HashSet<>();
    /** userId -> block moves left in this game. */
    @Getter(AccessLevel.NONE)
    private final Map<Long, Integer> blockMovesLeft = new HashMap<>();

    @Builder
    public GameRoom(String code, byte[][] map, RoomSettings settings) {
        this.code = code;
        this.map = (map != null) ? map : new byte[MAP_SIZE][MAP_SIZE];
        this.players = new ConcurrentHashMap<>();
        this.members = new LinkedHashMap<>();
        this.movableBlocks = new CopyOnWriteArrayList<>();
        this.round = 0; // 0 in the waiting room, 1 is the first round
        this.status = RoomStatus.WAITING;
        this.settings = (settings != null) ? settings : RoomSettings.DEFAULT;
    }

    /** Moves to the next round and clears who acted. Round 1 is the first round of a game. */
    public void beginRound(long thinkingEndsAt, long moveDeadline) {
        this.round++;
        this.thinkingEndsAt = thinkingEndsAt;
        this.moveDeadline = moveDeadline;
        this.actedThisRound.clear();
    }

    public boolean hasActed(Long userId) {
        return actedThisRound.contains(userId);
    }

    public void markActed(Long userId) {
        actedThisRound.add(userId);
    }

    /** True when every member in the room used their action this round. */
    public boolean allActed() {
        return actedThisRound.containsAll(members.keySet());
    }

    /** Members who have not acted this round, in join order. */
    public List<Long> notActed() {
        return members.keySet().stream().filter(id -> !actedThisRound.contains(id)).toList();
    }

    public int getBlockMovesLeft(Long userId) {
        return blockMovesLeft.getOrDefault(userId, 0);
    }

    /** Uses one block move of the player. Call only after checking {@link #getBlockMovesLeft}. */
    public void useBlockMove(Long userId) {
        blockMovesLeft.computeIfPresent(userId, (id, left) -> Math.max(0, left - 1));
    }

    /** True if the tile under the player is a goal tile (upper 4 bits 0100). */
    public boolean isOnGoal(Long userId) {
        RoomPlayer p = players.get(userId);
        if (p == null || p.y() < 0 || p.y() >= map.length || p.x() < 0 || p.x() >= map[p.y()].length) {
            return false;
        }
        return ((map[p.y()][p.x()] >> 4) & 0x0F) == GOAL_TILE_TYPE;
    }

    /** Upper 4 bits of a goal tile. */
    public static final int GOAL_TILE_TYPE = 0b0100;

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
        actedThisRound.remove(userId);
        blockMovesLeft.remove(userId);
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
        this.round = 0;
        actedThisRound.clear();
        blockMovesLeft.clear();
        members.keySet().forEach(id -> blockMovesLeft.put(id, BLOCK_MOVES_PER_PLAYER));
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
