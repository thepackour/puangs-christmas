package com.puang.domain.room.service;

import com.puang.domain.room.dto.event.RoomSnapshotPayload;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Opens the SSE stream of a room.
 * Game logic sends events with {@link SseHub#sendToRoom(GameEvent)} directly.
 */
@Service
@RequiredArgsConstructor
public class RoomEventService {

    private final RoomService roomService;
    private final SseHub sseHub;

    public SseEmitter subscribe(String roomCode, Long userId) {
        GameRoom room = roomService.getRoom(roomCode);
        GameEvent snapshot;
        synchronized (room) {
            if (!room.getLobby().isMember(userId)) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }
            snapshot = GameEvent.of(
                    GameEventType.SNAPSHOT, room.getCode(), room.getRoundState().getNumber(), RoomSnapshotPayload.from(room));
        }
        return sseHub.subscribe(room.getCode(), userId, snapshot);
    }
}
