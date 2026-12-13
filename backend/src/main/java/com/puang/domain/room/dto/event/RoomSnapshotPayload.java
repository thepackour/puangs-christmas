package com.puang.domain.room.dto.event;

import com.puang.domain.room.dto.RoomResponse;
import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.Lobby;
import com.puang.domain.room.model.MovableBlock;
import com.puang.domain.room.model.RoomMember;
import com.puang.domain.room.model.RoomPlayer;
import com.puang.domain.room.model.RoundState;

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
 * @param ranking       userIds who reached the goal so far, in arrival order (index 0 is 1st place)
 */
public record RoomSnapshotPayload(
        int[][] map,
        List<PlayerState> players,
        List<BlockState> movableBlocks,
        GameRoom.RoomStatus status,
        Long hostId,
        RoomResponse.SettingsResponse settings,
        RoundInfo round,
        List<Long> ranking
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
    public record RoundInfo(int number, long thinkingEndsAt, long moveDeadline,
                             List<Long> actedUserIds, Map<Long, Integer> blockMovesLeft) {}

    /**
     * Lobby fields (nickname, colorIndex, ready) are null/0/false for a player
     * that was added by game code without joining through RoomService.
     * {@code connected} is false while the player's app is disconnected; they are still in the room.
     */
    public record PlayerState(Long userId, int x, int y, String nickname, int colorIndex, boolean ready,
                              boolean connected) {}

    public record BlockState(int id, int x, int y) {}

    public static RoomSnapshotPayload from(GameRoom room) {
        Lobby lobby = room.getLobby();
        Board board = room.getBoard();

        // Members first in join order, then any player added by game code only.
        List<PlayerState> players = new ArrayList<>();
        for (RoomMember m : lobby.getMembers()) {
            RoomPlayer p = board.getPlayer(m.userId());
            players.add(new PlayerState(m.userId(), p != null ? p.x() : 0, p != null ? p.y() : 0,
                    m.nickname(), m.colorIndex(), m.ready(), m.connected()));
        }
        board.getPlayers().values().stream()
                .filter(p -> !lobby.isMember(p.userId()))
                .forEach(p -> players.add(new PlayerState(p.userId(), p.x(), p.y(), null, 0, false, true)));

        List<MovableBlock> blocks = board.getMovableBlocks();
        List<BlockState> movableBlocks = IntStream.range(0, blocks.size())
                .mapToObj(i -> new BlockState(i, blocks.get(i).x(), blocks.get(i).y()))
                .toList();

        return new RoomSnapshotPayload(RoomResponse.toUnsigned(board.getMap()), players, movableBlocks,
                room.getStatus(), lobby.getHostId(), RoomResponse.SettingsResponse.from(room),
                roundInfo(room), List.copyOf(board.getFinishOrder()));
    }

    private static RoundInfo roundInfo(GameRoom room) {
        RoundState round = room.getRoundState();
        if (room.getStatus() != GameRoom.RoomStatus.PLAYING || round.getNumber() == 0) {
            return null;
        }
        List<Long> memberIds = room.getRacingMemberIds();
        Map<Long, Integer> left = new LinkedHashMap<>();
        memberIds.forEach(id -> left.put(id, round.getBlockMovesLeft(id)));
        List<Long> acted = memberIds.stream().filter(round::hasActed).toList();
        return new RoundInfo(round.getNumber(), round.getThinkingEndsAt(), round.getMoveDeadline(), acted, left);
    }
}
