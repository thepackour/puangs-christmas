package com.puang.domain.room.dto;

import com.puang.domain.room.model.GameRoom;
import java.util.Arrays;
import java.util.List;

/**
 * A room as returned by the room API.
 *
 * @param code    room code used to join and to subscribe to events
 * @param round   current round, starting at 1
 * @param map     tiles[y][x] as unsigned byte values (0-255)
 * @param players players in the room and their positions
 */
public record RoomResponse(
        String code,
        int round,
        int[][] map,
        List<PlayerResponse> players
) {

    public record PlayerResponse(Long userId, int x, int y) {}

    public static RoomResponse from(GameRoom room) {
        int[][] map = Arrays.stream(room.getMap())
                .map(row -> {
                    int[] out = new int[row.length];
                    for (int i = 0; i < row.length; i++) {
                        out[i] = Byte.toUnsignedInt(row[i]);
                    }
                    return out;
                })
                .toArray(int[][]::new);
        List<PlayerResponse> players = room.getPlayers().values().stream()
                .map(p -> new PlayerResponse(p.userId(), p.x(), p.y()))
                .toList();
        return new RoomResponse(room.getCode(), room.getRound(), map, players);
    }
}
