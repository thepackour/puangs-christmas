package com.puang.domain.player.service;

import com.puang.domain.player.dto.BlockMoveResponse;
import com.puang.domain.player.dto.MoveResponse;
import com.puang.domain.room.dto.event.BlockMovedPayload;
import com.puang.domain.room.dto.event.PlayerMovedPayload;
import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.dto.event.TileChange;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.Direction;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.MovableBlock;
import com.puang.domain.room.model.RoomPlayer;
import com.puang.domain.room.model.SlideResult;
import com.puang.domain.room.service.RoomService;
import com.puang.domain.room.service.RoundService;
import com.puang.domain.room.service.RoundService.ActionType;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Moves in a running game. Each move is the player's one action of the round, so it runs inside
 * {@link RoundService#act}: under the room lock, in the order requests reach the server.
 * RoundService then checks the goal (first to stop on it wins) and the end of the round.
 *
 * <p>Ported from the feat/#12 move code (Djarahi): DB chunks, daily moves and seq were replaced by
 * the room's in-memory 16x16 board and the round rules.
 */
@Service
@RequiredArgsConstructor
public class PlayerMoveService {

    private final RoomService roomService;
    private final RoundService roundService;
    private final SseHub sseHub;

    /** Slides the caller's own character. Sends PLAYER_MOVED. */
    public MoveResponse moveSelf(String roomCode, Long userId, Direction direction) {
        GameRoom room = roomService.getRoom(roomCode);
        return roundService.act(room.getCode(), userId, ActionType.MOVE_SELF, () -> {
            Board board = room.getBoard();
            RoomPlayer player = board.getPlayer(userId);
            if (player == null) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }

            SlideResult slide = board.slide(player.x(), player.y(), direction);
            if (slide.isNoop()) {
                // Throwing keeps the player's action for this round.
                throw new ProjectException(RoomErrorCode.CANNOT_MOVE);
            }
            board.putPlayer(new RoomPlayer(userId, slide.endX(), slide.endY()));

            Position from = new Position(player.x(), player.y());
            Position to = new Position(slide.endX(), slide.endY());
            TileChange hitWall = toTileChange(slide.hitWall());
            sseHub.sendToRoom(GameEvent.of(GameEventType.PLAYER_MOVED, room.getCode(),
                    room.getRoundState().getNumber(), new PlayerMovedPayload(userId, from, to, hitWall)));

            return new MoveResponse(userId, direction, from, to, toPositions(slide.path()), hitWall,
                    board.isOnGoal(userId));
        });
    }

    /**
     * Slides a movable block like a player: it stops at walls, players and other blocks.
     * Uses one of the caller's {@link com.puang.domain.room.model.RoundState#BLOCK_MOVES_PER_PLAYER}
     * block moves per game. Sends BLOCK_MOVED.
     */
    public BlockMoveResponse moveBlock(String roomCode, Long userId, int blockId, Direction direction) {
        GameRoom room = roomService.getRoom(roomCode);
        return roundService.act(room.getCode(), userId, ActionType.MOVE_BLOCK, () -> {
            Board board = room.getBoard();
            MovableBlock block = board.getBlock(blockId);
            if (block == null) {
                throw new ProjectException(RoomErrorCode.BLOCK_NOT_FOUND);
            }

            SlideResult slide = board.slide(block.x(), block.y(), direction);
            if (slide.isNoop()) {
                throw new ProjectException(RoomErrorCode.CANNOT_MOVE);
            }
            board.moveBlock(blockId, slide.endX(), slide.endY());

            // act() takes the block move after this returns, so count it here.
            int remaining = room.getRoundState().getBlockMovesLeft(userId) - 1;
            Position from = new Position(block.x(), block.y());
            Position to = new Position(slide.endX(), slide.endY());
            TileChange hitWall = toTileChange(slide.hitWall());
            sseHub.sendToRoom(GameEvent.of(GameEventType.BLOCK_MOVED, room.getCode(),
                    room.getRoundState().getNumber(),
                    new BlockMovedPayload(blockId, from, to, userId, remaining, hitWall)));

            return new BlockMoveResponse(blockId, direction, from, to, toPositions(slide.path()), hitWall, remaining);
        });
    }

    static TileChange toTileChange(SlideResult.TileHit hit) {
        return hit == null ? null : new TileChange(hit.x(), hit.y(), hit.tile());
    }

    static List<Position> toPositions(List<SlideResult.Cell> path) {
        return path.stream().map(c -> new Position(c.x(), c.y())).toList();
    }
}
