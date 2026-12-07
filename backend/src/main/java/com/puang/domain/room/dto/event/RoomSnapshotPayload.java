package com.puang.domain.room.dto.event;

import com.puang.domain.room.model.GameRoom;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Payload of SNAPSHOT: everything the app needs to draw the room from scratch.
 *
 * @param map           tiles[y][x] as unsigned byte values (0-255), see maps/README.md
 * @param players       players in the room and their positions
 * @param movableBlocks movable blocks; {@code id} is the block's index in the room
 */
public record RoomSnapshotPayload(
        int[][] map,
        List<PlayerState> players,
        List<BlockState> movableBlocks
) {

    public record PlayerState(Long userId, int x, int y) {}

    public record BlockState(int id, int x, int y) {}

    public static RoomSnapshotPayload from(GameRoom room) {
        // byte[] would be serialized as a Base64 string, so convert to int[][].
        byte[][] tiles = room.getMap();
        int[][] map = new int[tiles.length][];
        for (int y = 0; y < tiles.length; y++) {
            map[y] = new int[tiles[y].length];
            for (int x = 0; x < tiles[y].length; x++) {
                map[y][x] = Byte.toUnsignedInt(tiles[y][x]);
            }
        }

        List<PlayerState> players = room.getPlayers().values().stream()
                .map(p -> new PlayerState(p.userId(), p.x(), p.y()))
                .toList();

        List<GameRoom.MovableBlock> blocks = room.getMovableBlocks();
        List<BlockState> movableBlocks = IntStream.range(0, blocks.size())
                .mapToObj(i -> new BlockState(i, blocks.get(i).x(), blocks.get(i).y()))
                .toList();

        return new RoomSnapshotPayload(map, players, movableBlocks);
    }
}
