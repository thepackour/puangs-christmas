package com.puang.domain.room.service;


import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.global.exception.ProjectException;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RoomService {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // Excludes ambiguous O/0/I/1
    private static final int CODE_LENGTH = 6;
    private static final int MAX_CODE_ATTEMPTS = 10;

    private final RoomRepository roomRepository;
    private final SecureRandom random = new SecureRandom();

    /**
     * Get a room by its room code.
     */
    public GameRoom getRoom(String code) {
        return roomRepository.findByCode(code)
                .orElseThrow(() -> new ProjectException(RoomErrorCode.ROOM_NOT_FOUND));
    }

    /**
     * Create a new room with a generated unique room code and initial map data.
     */
    public GameRoom createRoom(byte[][] map) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = generateRoomCode();
            GameRoom room = GameRoom.builder()
                    .code(code)
                    .map(map)
                    .build();

            if (roomRepository.save(room)) {
                return room;
            }
        }
        throw new ProjectException(RoomErrorCode.ROOM_CODE_GENERATION_FAILED);
    }

    /**
     * Overload if a room is created with a blank 16x16 map.
     */
    public GameRoom createRoom() {
        return createRoom(new byte[GameRoom.MAP_SIZE][GameRoom.MAP_SIZE]);
    }

    /**
     * Delete a room by its room code.
     */
    public void deleteRoom(String code) {
        if (!roomRepository.existsByCode(code)) {
            throw new ProjectException(RoomErrorCode.ROOM_NOT_FOUND);
        }
        roomRepository.deleteByCode(code);
    }

    private String generateRoomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
