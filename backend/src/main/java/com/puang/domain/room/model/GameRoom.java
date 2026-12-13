package com.puang.domain.room.model;

import com.puang.domain.map.model.GameMap;
import java.util.List;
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
    /** How many players the current game started with. 1 means a solo game. */
    private int playersAtStart;
    private RoomSettings settings;
    /** The premade map picked in settings, or null for a blank map (tests, maps missing). */
    private GameMap gameMap;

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

    /** Members who have not reached the goal yet, in join order. Only they act in a round. */
    public List<Long> getRacingMemberIds() {
        return lobby.getMemberIds().stream().filter(id -> !board.isFinished(id)).toList();
    }

    public boolean isFull() {
        return lobby.size() >= settings.maxPlayers();
    }

    public void changeSettings(RoomSettings settings) {
        this.settings = settings;
    }

    /** Loads a premade map and moves every member to that map's spawn point of their slot. */
    public void changeMap(GameMap gameMap) {
        this.gameMap = gameMap;
        this.settings = settings.withMapId(gameMap.id());
        board.loadMap(gameMap);
        lobby.getMembers().forEach(m -> board.placeAtSpawn(m.userId(), m.colorIndex()));
    }

    /** Starts the game: clears ready, arrivals and the round state (round 0, block moves refilled). */
    public void start() {
        status = RoomStatus.PLAYING;
        playersAtStart = lobby.size();
        board.clearFinished();
        lobby.clearReady();
        roundState.reset(lobby.getMemberIds());
    }

    public void end() {
        status = RoomStatus.ENDED;
    }

    /**
     * Turns a finished game back into a waiting room for a replay: reloads the map
     * (broken walls and moved blocks come back), puts every member on their spawn,
     * clears ready and the round state. Members, host, slots and settings stay.
     */
    public void backToWaiting() {
        status = RoomStatus.WAITING;
        if (gameMap != null) {
            board.loadMap(gameMap);
        }
        lobby.getMembers().forEach(m -> board.placeAtSpawn(m.userId(), m.colorIndex()));
        board.clearFinished();
        lobby.clearReady();
        roundState.reset(lobby.getMemberIds());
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
     * @param mapId            id of the premade map (see MapRepository) or "random" (see MapGenerator), null for a blank map
     */
    public record RoomSettings(int maxPlayers, int roundTimeSeconds, String mapId) {
        public static final int MIN_PLAYERS_LIMIT = 2;
        public static final int MAX_PLAYERS_LIMIT = Lobby.SLOT_COUNT;
        public static final int MIN_ROUND_TIME = 10;
        public static final int MAX_ROUND_TIME = 120;
        /** mapId null: RoomService fills in the default map when it creates the room. */
        public static final RoomSettings DEFAULT = new RoomSettings(4, 30, null);

        public RoomSettings withMapId(String mapId) {
            return new RoomSettings(maxPlayers, roundTimeSeconds, mapId);
        }
    }
}
