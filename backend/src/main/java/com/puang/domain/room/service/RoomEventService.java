package com.puang.domain.room.service;

import com.puang.domain.room.dto.event.PlayerConnectionPayload;
import com.puang.domain.room.dto.event.RoomSnapshotPayload;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Opens the SSE stream of a room and keeps each member's "connected" flag in step with it.
 * Game logic sends events with {@link SseHub#sendToRoom(GameEvent)} directly.
 *
 * <p>A player whose app disconnects stays in the room. The others get PLAYER_CONNECTION
 * (connected=false) and can show the player as offline; reconnecting sends connected=true.
 */
@Service
@RequiredArgsConstructor
public class RoomEventService {

    private final RoomService roomService;
    private final RoomRepository roomRepository;
    private final SseHub sseHub;

    @PostConstruct
    void listenForDisconnects() {
        sseHub.addDisconnectListener(this::onDisconnected);
    }

    public SseEmitter subscribe(String roomCode, Long userId) {
        GameRoom room = roomService.getRoom(roomCode);
        synchronized (room) {
            if (!room.getLobby().isMember(userId)) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }
            // Tell the others first; the new stream gets the same news in its SNAPSHOT.
            if (room.getLobby().setConnected(userId, true)) {
                sendConnection(room, userId, true);
            }
            GameEvent snapshot = GameEvent.of(
                    GameEventType.SNAPSHOT, room.getCode(), room.getRoundState().getNumber(), RoomSnapshotPayload.from(room));
            // Inside the lock, so a disconnect of the old stream can't mark the player offline in between.
            return sseHub.subscribe(room.getCode(), userId, snapshot);
        }
    }

    /** Called by {@link SseHub} when a member's stream ended by itself (app closed, network lost). */
    void onDisconnected(String roomCode, Long userId) {
        GameRoom room = roomRepository.findByCode(roomCode).orElse(null);
        if (room == null) {
            return;
        }
        synchronized (room) {
            // A newer stream may already be open.
            if (sseHub.isConnected(room.getCode(), userId)) {
                return;
            }
            if (room.getLobby().setConnected(userId, false)) {
                sendConnection(room, userId, false);
            }
        }
    }

    private void sendConnection(GameRoom room, Long userId, boolean connected) {
        sseHub.sendToRoom(GameEvent.of(GameEventType.PLAYER_CONNECTION, room.getCode(),
                room.getRoundState().getNumber(), new PlayerConnectionPayload(userId, connected)));
    }
}
