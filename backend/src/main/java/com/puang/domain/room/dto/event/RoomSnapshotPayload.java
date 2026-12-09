package com.puang.domain.room.dto.event;

import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.model.GameRoom;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Payload of SNAPSHOT: everything the app needs to draw the room from scratch.
 *
 * @param map           tiles[y][x] as unsigned byte values (0-255), see maps/README.md
 * @param players       players in the room and their positions
 * @param movableBlocks movable blocks; {@code id} is the block's index in the room
 * @param status        WAITING, PLAYING or ENDED
 * @param hostId        userId of the host
 * @param settings      max players and round time
 * @param round         current round, or null before the game starts
 */
public record RoomSnapshotPayload(
        int[][] map,
        List<PlayerState> players,
        List<BlockState> movableBlocks,
        GameRoom.RoomStatus status,
        Long hostId,
        RoomResponse.SettingsResponse settings,
        RoundState round
) {

    /**
     * Round state, so an app that (re)connects mid-game can draw the timers and buttons.
     *
     * @param number         round number, 1 for the first round
     * @param thinkingEndsAt epoch millis when actions start being accepted
     * @param moveDeadline   epoch millis when the round ends at the latest
     * @param actedUserIds   players who already used their action this round
     * @param blockMovesLeft userId -> block moves left in this game
     */
    public record RoundState(int number, long thinkingEndsAt, long moveDeadline,
                             List<Long> actedUserIds, Map<Long, Integer> blockMovesLeft) {}

    /**
     * Lobby fields (nickname, colorIndex, ready) are null/0/false for a player
     * that was added by game code without joining through RoomService.
     */
    public record PlayerState(Long userId, int x, int y, String nickname, int colorIndex, boolean ready) {}

    public record BlockState(int id, int x, int y) {}

    public static RoomSnapshotPayload from(GameRoom room) {
        // Members first in join order, then any player added by game code only.
        List<PlayerState> players = new ArrayList<>();
        for (GameRoom.RoomMember m : room.getMemberList()) {
            GameRoom.RoomPlayer p = room.getPlayers().get(m.userId());
            players.add(new PlayerState(m.userId(), p != null ? p.x() : 0, p != null ? p.y() : 0,
                    m.nickname(), m.colorIndex(), m.ready()));
        }
        room.getPlayers().values().stream()
                .filter(p -> !room.isMember(p.userId()))
                .forEach(p -> players.add(new PlayerState(p.userId(), p.x(), p.y(), null, 0, false)));

        List<GameRoom.MovableBlock> blocks = room.getMovableBlocks();
        List<BlockState> movableBlocks = IntStream.range(0, blocks.size())
                .mapToObj(i -> new BlockState(i, blocks.get(i).x(), blocks.get(i).y()))
                .toList();

        RoundState round = null;
        if (room.getStatus() == GameRoom.RoomStatus.PLAYING && room.getRound() > 0) {
            Map<Long, Integer> left = new LinkedHashMap<>();
            room.getMemberList().forEach(m -> left.put(m.userId(), room.getBlockMovesLeft(m.userId())));
            List<Long> acted = room.getMemberList().stream()
                    .map(GameRoom.RoomMember::userId)
                    .filter(room::hasActed)
                    .toList();
            round = new RoundState(room.getRound(), room.getThinkingEndsAt(), room.getMoveDeadline(), acted, left);
        }

        return new RoomSnapshotPayload(RoomResponse.toUnsigned(room.getMap()), players, movableBlocks,
                room.getStatus(), room.getHostId(), RoomResponse.SettingsResponse.from(room.getSettings()), round);
    }
}
