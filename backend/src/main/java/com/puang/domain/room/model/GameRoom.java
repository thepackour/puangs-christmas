package com.puang.domain.room.model;

import lombok.Builder;
import lombok.Getter;

/**
 * One game room in memory. Holds the room's code, status and settings, and three parts:
 * <ul>
 *   <li>{@link Lobby}: members, host, color slots, ready</li>
 *   <li>{@link Board}: map tiles, player positions, movable blocks</li>
 *   <li>{@link RoundState}: round number, deadlines, who acted, block moves left</li>
 * </ul>
 * Methods here only do what touches more than one part (join, leave, start).
 *
 * <p>The room object is also the lock: services change a room and its parts only inside
 * {@code synchronized (room)}, so none of these classes lock by themselves.
 */
@Getter
public class GameRoom {

    private final String code;
    private final Lobby lobby = new Lobby();
    private final Board board;
    private final RoundState roundState = new RoundState();
    private RoomStatus status = RoomStatus.WAITING;
    private RoomSettings settings;

    @Builder
    public GameRoom(String code, byte[][] map, RoomSettings settings) {
        this.code = code;
        this.board = new Board(map);
        this.settings = (settings != null) ? settings : RoomSettings.DEFAULT;
    }

    /** Adds a member to the lobby and puts them on their spawn corner. */
    public RoomMember join(Long userId, String nickname) {
        RoomMember member = lobby.join(userId, nickname);
        board.placeAtSpawn(userId, member.colorIndex());
        return member;
    }

    /** Removes a member from the lobby, the board and the round. */
    public void leave(Long userId) {
        lobby.leave(userId);
        board.removePlayer(userId);
        roundState.remove(userId);
    }

    public boolean isFull() {
        return lobby.size() >= settings.maxPlayers();
    }

    public void changeSettings(RoomSettings settings) {
        this.settings = settings;
    }

    /** Starts the game: clears ready and resets the round state (round 0, block moves refilled). */
    public void start() {
        status = RoomStatus.PLAYING;
        lobby.clearReady();
        roundState.reset(lobby.getMemberIds());
    }

    public void end() {
        status = RoomStatus.ENDED;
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
        public static final int MAX_PLAYERS_LIMIT = Lobby.SLOT_COUNT;
        public static final int MIN_ROUND_TIME = 10;
        public static final int MAX_ROUND_TIME = 120;
        public static final RoomSettings DEFAULT = new RoomSettings(4, 30);
    }
}
