package com.puang.domain.player.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.map.service.MapGenerator;
import com.puang.domain.player.dto.BlockMoveResponse;
import com.puang.domain.player.dto.MoveResponse;
import com.puang.domain.room.dto.RoomSettingsRequest;
import com.puang.domain.room.dto.event.BlockMovedPayload;
import com.puang.domain.room.dto.event.GameEndedPayload;
import com.puang.domain.room.dto.event.PlayerMovedPayload;
import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.Direction;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.MovableBlock;
import com.puang.domain.room.model.RoomPlayer;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.domain.room.service.RoomService;
import com.puang.domain.room.service.RoundService;
import com.puang.domain.room.service.RoundServiceFactory;
import com.puang.domain.user.entity.User;
import com.puang.domain.user.repository.UserRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import com.puang.global.util.TileCodec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PlayerMoveServiceTest {

    private static final long START = 1_000_000L;

    private final MutableClock clock = new MutableClock(START);
    private SseHub sseHub;
    private RoomService roomService;
    private PlayerMoveService moveService;
    private GameRoom room;
    private Board board;
    private String code;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(anyLong())).thenAnswer(inv ->
                Optional.of(User.create("u" + inv.getArgument(0) + "@test.com", "pw", "user" + inv.getArgument(0))));
        RoomRepository roomRepository = new RoomRepository();
        sseHub = mock(SseHub.class);
        ScheduledExecutorService timer = mock(ScheduledExecutorService.class);
        when(timer.schedule(any(Runnable.class), anyLong(), any(TimeUnit.class)))
                .thenAnswer(inv -> (ScheduledFuture) mock(ScheduledFuture.class));

        RoundService roundService = RoundServiceFactory.create(roomRepository, sseHub, clock, timer);
        roomService = new RoomService(roomRepository, userRepository, sseHub, roundService, MapRepository.of(), new MapGenerator());
        moveService = new PlayerMoveService(roomService, roundService, sseHub);

        // Blank map, player 1 at (0,0), player 2 at (15,0). Game started, thinking time over.
        code = roomService.createRoom(1L, new RoomSettingsRequest(2, 30)).code();
        roomService.joinRoom(code, 2L);
        roomService.setReady(code, 2L, true);
        roomService.startGame(code, 1L);
        room = roomService.getRoom(code);
        board = room.getBoard();
        clock.set(START + RoundService.THINKING_MILLIS);
    }

    @Test
    void moveSlidesUntilWallAndSendsPlayerMoved() {
        board.setTile(0, 7, TileCodec.of(TileCodec.WALL, 1));

        MoveResponse res = moveService.moveSelf(code, 1L, Direction.DOWN);

        assertThat(res.from()).isEqualTo(new Position(0, 0));
        assertThat(res.to()).isEqualTo(new Position(0, 6));
        assertThat(res.path()).hasSize(6);
        assertThat(res.reachedGoal()).isFalse();
        assertThat(board.getPlayer(1L)).isEqualTo(new RoomPlayer(1L, 0, 6));
        PlayerMovedPayload moved = (PlayerMovedPayload) lastEvent(GameEventType.PLAYER_MOVED).payload();
        assertThat(moved.userId()).isEqualTo(1L);
        assertThat(moved.to()).isEqualTo(new Position(0, 6));
        assertThat(room.getRoundState().hasActed(1L)).isTrue();
    }

    @Test
    void moveIsRejectedDuringThinkingTime() {
        clock.set(START + 1_000);

        assertError(() -> moveService.moveSelf(code, 1L, Direction.DOWN), RoomErrorCode.THINKING_TIME);
        assertThat(board.getPlayer(1L)).isEqualTo(new RoomPlayer(1L, 0, 0));
    }

    @Test
    void onlyOneActionPerRound() {
        moveService.moveSelf(code, 1L, Direction.DOWN);

        assertError(() -> moveService.moveSelf(code, 1L, Direction.RIGHT), RoomErrorCode.ALREADY_ACTED);
        board.getMovableBlocks().add(new MovableBlock(5, 5, (byte) 0));
        assertError(() -> moveService.moveBlock(code, 1L, 0, Direction.UP), RoomErrorCode.ALREADY_ACTED);
    }

    @Test
    void blockedMoveKeepsTheAction() {
        assertError(() -> moveService.moveSelf(code, 1L, Direction.UP), RoomErrorCode.CANNOT_MOVE);

        assertThat(room.getRoundState().hasActed(1L)).isFalse();
        moveService.moveSelf(code, 1L, Direction.DOWN);
        assertThat(board.getPlayer(1L).y()).isEqualTo(15);
    }

    @Test
    void stoppingOnGoalFinishesAndTheLastPlayerIsPutLast() {
        board.setTile(0, 5, TileCodec.of(TileCodec.GOAL, 0));
        board.setTile(0, 6, TileCodec.of(TileCodec.WALL, 0));

        MoveResponse res = moveService.moveSelf(code, 1L, Direction.DOWN);

        // Two players: once one finishes, the other does not play alone.
        assertThat(res.reachedGoal()).isTrue();
        assertThat(room.getStatus()).isEqualTo(GameRoom.RoomStatus.ENDED);
        GameEndedPayload ended = (GameEndedPayload) lastEvent(GameEventType.GAME_ENDED).payload();
        assertThat(ended.ranking()).containsExactly(1L, 2L);
        assertThat(ended.winnerIds()).containsExactly(1L);
    }

    @Test
    void firstRequestToReachGoalGetsFirstPlace() {
        // Both players could stop on a goal this round; the request that arrives first gets 1st place.
        board.setTile(0, 5, TileCodec.of(TileCodec.GOAL, 0));
        board.setTile(0, 6, TileCodec.of(TileCodec.WALL, 0));
        board.setTile(15, 5, TileCodec.of(TileCodec.GOAL, 0));
        board.setTile(15, 6, TileCodec.of(TileCodec.WALL, 0));

        moveService.moveSelf(code, 2L, Direction.DOWN);

        assertError(() -> moveService.moveSelf(code, 1L, Direction.DOWN), RoomErrorCode.GAME_NOT_PLAYING);
        GameEndedPayload ended = (GameEndedPayload) lastEvent(GameEventType.GAME_ENDED).payload();
        assertThat(ended.ranking()).containsExactly(2L, 1L);
    }

    @Test
    void finishedPlayerDoesNotBlockOthers() {
        // Player 2 finishes on (5,0); player 1 then slides right through that cell.
        board.setTile(5, 0, TileCodec.of(TileCodec.GOAL, 0));
        board.putPlayer(new RoomPlayer(2L, 5, 0));
        board.markFinished(2L);

        MoveResponse res = moveService.moveSelf(code, 1L, Direction.RIGHT);

        assertThat(res.to()).isEqualTo(new Position(15, 0));
    }

    @Test
    void passingOverGoalDoesNotWin() {
        board.setTile(0, 5, TileCodec.of(TileCodec.GOAL, 0));

        MoveResponse res = moveService.moveSelf(code, 1L, Direction.DOWN);

        assertThat(res.to()).isEqualTo(new Position(0, 15));
        assertThat(res.reachedGoal()).isFalse();
        assertThat(room.getStatus()).isEqualTo(GameRoom.RoomStatus.PLAYING);
    }

    @Test
    void blockSlidesAndSendsBlockMoved() {
        board.getMovableBlocks().add(new MovableBlock(5, 5, (byte) 0));
        board.setTile(9, 5, TileCodec.of(TileCodec.WALL, 0));

        BlockMoveResponse res = moveService.moveBlock(code, 1L, 0, Direction.RIGHT);

        assertThat(res.to()).isEqualTo(new Position(8, 5));
        assertThat(res.remainingBlockMoves()).isEqualTo(1);
        assertThat(board.getBlock(0)).isEqualTo(new MovableBlock(8, 5, (byte) 0));
        assertThat(room.getRoundState().getBlockMovesLeft(1L)).isEqualTo(1);
        BlockMovedPayload moved = (BlockMovedPayload) lastEvent(GameEventType.BLOCK_MOVED).payload();
        assertThat(moved.movedBy()).isEqualTo(1L);
        assertThat(moved.remainingBlockMoves()).isEqualTo(1);
    }

    @Test
    void blockMovesAreLimitedToTwoPerPlayerPerGame() {
        board.getMovableBlocks().add(new MovableBlock(5, 5, (byte) 0));

        moveService.moveBlock(code, 1L, 0, Direction.RIGHT);   // round 1
        moveService.moveSelf(code, 2L, Direction.DOWN);        // everyone acted -> round 2
        clock.set(clock.millis() + RoundService.THINKING_MILLIS);
        moveService.moveBlock(code, 1L, 0, Direction.LEFT);    // round 2
        moveService.moveSelf(code, 2L, Direction.UP);          // -> round 3
        clock.set(clock.millis() + RoundService.THINKING_MILLIS);

        assertThat(room.getRoundState().getNumber()).isEqualTo(3);
        assertError(() -> moveService.moveBlock(code, 1L, 0, Direction.RIGHT), RoomErrorCode.NO_BLOCK_MOVES_LEFT);
        moveService.moveSelf(code, 1L, Direction.DOWN);
    }

    @Test
    void unknownBlockIsRejected() {
        assertError(() -> moveService.moveBlock(code, 1L, 3, Direction.RIGHT), RoomErrorCode.BLOCK_NOT_FOUND);
        assertThat(room.getRoundState().hasActed(1L)).isFalse();
    }

    private GameEvent lastEvent(GameEventType type) {
        ArgumentCaptor<GameEvent> captor = ArgumentCaptor.forClass(GameEvent.class);
        verify(sseHub, atLeastOnce()).sendToRoom(captor.capture());
        List<GameEvent> events = captor.getAllValues().stream().filter(e -> e.type() == type).toList();
        assertThat(events).as("events of type %s", type).isNotEmpty();
        return events.get(events.size() - 1);
    }

    private static void assertError(Runnable call, RoomErrorCode code) {
        assertThatThrownBy(call::run)
                .isInstanceOf(ProjectException.class)
                .satisfies(e -> assertThat(((ProjectException) e).getErrorCode()).isEqualTo(code));
    }

    private static final class MutableClock extends Clock {
        private long millis;

        MutableClock(long millis) {
            this.millis = millis;
        }

        void set(long millis) {
            this.millis = millis;
        }

        @Override
        public long millis() {
            return millis;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
