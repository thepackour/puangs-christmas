package com.puang.domain.room.service;


import com.puang.domain.map.exception.MapErrorCode;
import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.map.service.MapGenerator;
import com.puang.domain.room.dto.CreateRoomResponse;
import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.dto.RoomSettingsRequest;
import com.puang.domain.room.dto.event.GameStartedPayload;
import com.puang.domain.room.dto.event.PlayerJoinedPayload;
import com.puang.domain.room.dto.event.PlayerLeftPayload;
import com.puang.domain.room.dto.event.PlayerReadyPayload;
import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.dto.event.RoomResetPayload;
import com.puang.domain.room.dto.event.RoomSettingsChangedPayload;
import com.puang.domain.room.dto.event.RoomSnapshotPayload;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.Lobby;
import com.puang.domain.room.model.RoomMember;
import com.puang.domain.room.model.RoomPlayer;
import com.puang.domain.room.model.GameRoom.RoomSettings;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.domain.user.entity.User;
import com.puang.domain.user.exception.UserErrorCode;
import com.puang.domain.user.repository.UserRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Creates rooms and runs the waiting room (join, leave, ready, settings, start).
 * Every change to a room happens inside {@code synchronized (room)}, so requests that
 * arrive at the same time are applied one by one.
 */
@Service
@RequiredArgsConstructor
public class RoomService {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // Excludes ambiguous O/0/I/1
    private static final int CODE_LENGTH = 6;
    private static final int MAX_CODE_ATTEMPTS = 10;
    /** Players needed to start. 1 so the game can be tested alone; raise to 2 later. */
    private static final int MIN_PLAYERS_TO_START = 1;

    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final SseHub sseHub;
    private final RoundService roundService;
    private final MapRepository mapRepository;
    private final MapGenerator mapGenerator;
    private final SecureRandom random = new SecureRandom();

    /**
     * Get the room object by its room code. For game logic in other services (events, moves) that needs the live room.
     * Controllers should use {@link #getRoomInfo(String)} instead.
     */
    public GameRoom getRoom(String code) {
        return roomRepository.findByCode(normalize(code))
                .orElseThrow(() -> new ProjectException(RoomErrorCode.ROOM_NOT_FOUND));
    }

    /**
     * Get a room as a response DTO by its room code.
     */
    public RoomResponse getRoomInfo(String code) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            return RoomResponse.from(room);
        }
    }

    /**
     * Create a new room with a generated unique room code and initial map data.
     */
    public CreateRoomResponse createRoom(byte[][] map) {
        return new CreateRoomResponse(saveNewRoom(map, RoomSettings.DEFAULT).getCode());
    }

    /**
     * Overload if a room is created with a blank 16x16 map.
     */
    public CreateRoomResponse createRoom() {
        return createRoom(new byte[Board.SIZE][Board.SIZE]);
    }

    /**
     * Creates a room with the given settings and puts the creator in it as the host.
     * Without a mapId the room starts with the default map (the first premade map).
     */
    public RoomResponse createRoom(Long userId, RoomSettingsRequest request) {
        RoomSettings settings = (request != null) ? request.applyTo(RoomSettings.DEFAULT) : RoomSettings.DEFAULT;
        GameMap gameMap = (settings.mapId() != null)
                ? findMap(settings.mapId())
                : mapRepository.findDefault().orElse(null);
        GameRoom room = saveNewRoom(new byte[Board.SIZE][Board.SIZE], settings);
        synchronized (room) {
            if (gameMap != null) {
                room.changeMap(gameMap);
            }
            room.join(userId, findNickname(userId));
            return RoomResponse.from(room);
        }
    }

    /**
     * Joins a room in the waiting state. Joining a room you are already in just returns it,
     * so the app can call this again after a reconnect.
     */
    public RoomResponse joinRoom(String code, Long userId) {
        GameRoom room = getRoom(code);
        String nickname = findNickname(userId);
        synchronized (room) {
            if (room.getLobby().isMember(userId)) {
                return RoomResponse.from(room);
            }
            if (room.getStatus() != GameRoom.RoomStatus.WAITING) {
                throw new ProjectException(RoomErrorCode.GAME_ALREADY_STARTED);
            }
            if (room.isFull()) {
                throw new ProjectException(RoomErrorCode.ROOM_FULL);
            }
            RoomMember member = room.join(userId, nickname);
            RoomPlayer p = room.getBoard().getPlayer(userId);
            send(room, GameEventType.PLAYER_JOINED, new PlayerJoinedPayload(
                    userId, new Position(p.x(), p.y()), member.nickname(), member.colorIndex()));
            return RoomResponse.from(room);
        }
    }

    /**
     * Leaves a room. The earliest joined player becomes host if the host left,
     * and the room is deleted when the last player leaves.
     */
    public void leaveRoom(String code, Long userId) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            if (!room.getLobby().isMember(userId)) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }
            room.leave(userId);
            sseHub.disconnect(room.getCode(), userId);
            if (room.getLobby().isEmpty()) {
                roundService.cancelTimer(room.getCode());
                roomRepository.deleteByCode(room.getCode());
                sseHub.closeRoom(room.getCode());
                return;
            }
            send(room, GameEventType.PLAYER_LEFT, new PlayerLeftPayload(userId, room.getLobby().getHostId()));
            // In a running game, the round may be over now if everyone left acted already.
            roundService.onPlayerLeft(room);
        }
    }

    /** Presses or cancels ready. The host does not ready up; they start the game instead. */
    public void setReady(String code, Long userId, boolean ready) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            requireWaitingMember(room, userId);
            Lobby lobby = room.getLobby();
            if (lobby.isHost(userId)) {
                return;
            }
            lobby.setReady(userId, ready);
            send(room, GameEventType.PLAYER_READY, new PlayerReadyPayload(userId, ready));
        }
    }

    /** Changes max players and/or round time. Host only, before the game starts. */
    public RoomResponse updateSettings(String code, Long userId, RoomSettingsRequest request) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            requireWaitingMember(room, userId);
            requireHost(room, userId);
            RoomSettings settings = request.applyTo(room.getSettings());
            if (settings.maxPlayers() < room.getLobby().size()) {
                throw new ProjectException(RoomErrorCode.MAX_PLAYERS_BELOW_CURRENT);
            }
            // Look the map up before changing anything, so a bad mapId leaves the room as it was.
            GameMap newMap = (request.mapId() != null && !request.mapId().equals(room.getSettings().mapId()))
                    ? findMap(request.mapId())
                    : null;
            room.changeSettings(settings);
            if (newMap != null) {
                room.changeMap(newMap);
            }
            String mapName = room.getGameMap() != null ? room.getGameMap().name() : null;
            send(room, GameEventType.ROOM_SETTINGS_CHANGED, new RoomSettingsChangedPayload(
                    settings.maxPlayers(), settings.roundTimeSeconds(), settings.mapId(), mapName));
            return RoomResponse.from(room);
        }
    }

    /**
     * Starts the game. Host only, and every other player must be ready.
     * Sends GAME_STARTED with the starting state, then starts round 1 (ROUND_STARTED).
     */
    public void startGame(String code, Long userId) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            requireWaitingMember(room, userId);
            requireHost(room, userId);
            Lobby lobby = room.getLobby();
            if (lobby.size() < MIN_PLAYERS_TO_START) {
                throw new ProjectException(RoomErrorCode.NOT_ENOUGH_PLAYERS);
            }
            if (!lobby.allGuestsReady()) {
                throw new ProjectException(RoomErrorCode.PLAYERS_NOT_READY);
            }
            if (isRandomMap(room)) {
                room.changeMap(newRandomMap());
            }
            room.start();
            send(room, GameEventType.GAME_STARTED, new GameStartedPayload(RoomSnapshotPayload.from(room)));
            roundService.startFirstRound(room);
        }
    }

    /**
     * Replay: takes a finished room back to the waiting room. Any member can do it.
     * The first call resets the room (map, positions, blocks, rounds, ready) and sends ROOM_RESET;
     * later calls find the room already waiting and just return it.
     * Players who have not pressed Replay yet stay on their result screen and are not ready,
     * so the host can't start the next game without them (they can still leave).
     */
    public RoomResponse replay(String code, Long userId) {
        GameRoom room = getRoom(code);
        synchronized (room) {
            if (!room.getLobby().isMember(userId)) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }
            switch (room.getStatus()) {
                case PLAYING -> throw new ProjectException(RoomErrorCode.GAME_NOT_ENDED);
                case ENDED -> {
                    roundService.cancelTimer(room.getCode());
                    room.backToWaiting();
                    if (isRandomMap(room)) {
                        // Hide the last game's map again; the next start makes a new one.
                        room.changeMap(MapGenerator.placeholder());
                    }
                    send(room, GameEventType.ROOM_RESET, new RoomResetPayload(RoomSnapshotPayload.from(room)));
                }
                case WAITING -> {
                    // Someone else already pressed Replay.
                }
            }
            return RoomResponse.from(room);
        }
    }

    /**
     * Delete a room by its room code.
     */
    public void deleteRoom(String code) {
        String key = normalize(code);
        if (!roomRepository.existsByCode(key)) {
            throw new ProjectException(RoomErrorCode.ROOM_NOT_FOUND);
        }
        roundService.cancelTimer(key);
        roomRepository.deleteByCode(key);
        sseHub.closeRoom(key);
    }

    private GameRoom saveNewRoom(byte[][] map, RoomSettings settings) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            GameRoom room = GameRoom.builder()
                    .code(generateRoomCode())
                    .map(map)
                    .settings(settings)
                    .build();
            if (roomRepository.save(room)) {
                return room;
            }
        }
        throw new ProjectException(RoomErrorCode.ROOM_CODE_GENERATION_FAILED);
    }

    private void requireWaitingMember(GameRoom room, Long userId) {
        if (!room.getLobby().isMember(userId)) {
            throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
        }
        if (room.getStatus() != GameRoom.RoomStatus.WAITING) {
            throw new ProjectException(RoomErrorCode.GAME_ALREADY_STARTED);
        }
    }

    private void requireHost(GameRoom room, Long userId) {
        if (!room.getLobby().isHost(userId)) {
            throw new ProjectException(RoomErrorCode.NOT_ROOM_HOST);
        }
    }

    private void send(GameRoom room, GameEventType type, Object payload) {
        sseHub.sendToRoom(GameEvent.of(type, room.getCode(), room.getRoundState().getNumber(), payload));
    }

    /** A premade map, or the "Random" placeholder (the real random map is made at game start). */
    private GameMap findMap(String mapId) {
        if (MapGenerator.RANDOM_ID.equals(mapId)) {
            return MapGenerator.placeholder();
        }
        return mapRepository.findById(mapId)
                .orElseThrow(() -> new ProjectException(MapErrorCode.MAP_NOT_FOUND));
    }

    private boolean isRandomMap(GameRoom room) {
        return MapGenerator.RANDOM_ID.equals(room.getSettings().mapId());
    }

    /**
     * A new random map. If no fair one was found, the default premade map is used under the
     * "Random" id, so the room keeps "Random" picked for the next game.
     */
    private GameMap newRandomMap() {
        return mapGenerator.generate()
                .or(() -> mapRepository.findDefault().map(m -> new GameMap(MapGenerator.RANDOM_ID,
                        MapGenerator.RANDOM_NAME, m.tiles(), m.goal(), m.spawns(), m.movableBlocks())))
                .orElseGet(MapGenerator::placeholder);
    }

    private String findNickname(Long userId) {
        return userRepository.findById(userId)
                .map(User::getNickname)
                .orElseThrow(() -> new ProjectException(UserErrorCode.USER_NOT_FOUND));
    }

    /** Codes are upper case; accept "ab12cd" typed in lower case too. */
    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    private String generateRoomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
