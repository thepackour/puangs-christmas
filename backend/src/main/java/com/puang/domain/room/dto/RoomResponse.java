package com.puang.domain.room.dto;

import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.Lobby;
import com.puang.domain.room.model.RoomPlayer;
import java.util.List;

/**
 * A room as returned by the room API.
 *
 * @param code     room code used to join and to subscribe to events
 * @param status   WAITING, PLAYING or ENDED
 * @param round    current round: 0 in the waiting room, 1 is the first round
 * @param hostId   userId of the host (the only one who can change settings and start)
 * @param settings max players, round time and map
 * @param map      tiles[y][x] as unsigned byte values (0-255)
 * @param players  players in join order
 */
public record RoomResponse(
        String code,
        GameRoom.RoomStatus status,
        int round,
        Long hostId,
        SettingsResponse settings,
        int[][] map,
        List<PlayerResponse> players
) {

    /** {@code mapId}/{@code mapName} are null when the room has no premade map. */
    public record SettingsResponse(int maxPlayers, int roundTimeSeconds, String mapId, String mapName) {
        public static SettingsResponse from(GameRoom room) {
            GameRoom.RoomSettings s = room.getSettings();
            String mapName = room.getGameMap() != null ? room.getGameMap().name() : null;
            return new SettingsResponse(s.maxPlayers(), s.roundTimeSeconds(), s.mapId(), mapName);
        }
    }

    /**
     * @param colorIndex 0-3, the player color and spawn corner (0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right)
     * @param ready      always false for the host, who starts the game instead
     * @param connected  false while the player's app is disconnected (they are still in the room)
     */
    public record PlayerResponse(
            Long userId, String nickname, int colorIndex, boolean ready, boolean host, int x, int y,
            boolean connected) {}

    /** Call while holding the room lock so the member list and positions match. */
    public static RoomResponse from(GameRoom room) {
        Lobby lobby = room.getLobby();
        Board board = room.getBoard();
        List<PlayerResponse> players = lobby.getMembers().stream()
                .map(m -> {
                    RoomPlayer p = board.getPlayer(m.userId());
                    return new PlayerResponse(m.userId(), m.nickname(), m.colorIndex(), m.ready(),
                            lobby.isHost(m.userId()), p != null ? p.x() : 0, p != null ? p.y() : 0, m.connected());
                })
                .toList();
        return new RoomResponse(room.getCode(), room.getStatus(), room.getRoundState().getNumber(),
                lobby.getHostId(), SettingsResponse.from(room), toUnsigned(board.getMap()), players);
    }

    /** byte[] would be serialized as a Base64 string, so convert to int[][]. */
    public static int[][] toUnsigned(byte[][] tiles) {
        int[][] map = new int[tiles.length][];
        for (int y = 0; y < tiles.length; y++) {
            map[y] = new int[tiles[y].length];
            for (int x = 0; x < tiles[y].length; x++) {
                map[y][x] = Byte.toUnsignedInt(tiles[y][x]);
            }
        }
        return map;
    }
}
