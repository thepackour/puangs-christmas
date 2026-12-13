package com.puang.domain.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.puang.domain.room.dto.RoomSettingsRequest;
import com.puang.domain.room.dto.event.GameEndedPayload;
import com.puang.domain.room.dto.event.PlayerFinishedPayload;
import com.puang.domain.room.dto.event.RoomSnapshotPayload;
import com.puang.domain.room.dto.event.RoundEndedPayload;
import com.puang.domain.room.dto.event.RoundStartedPayload;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.RoomPlayer;
import com.puang.domain.room.model.RoundState;
import com.puang.domain.map.repository.MapRepository;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.domain.room.service.RoundService.ActionType;
import com.puang.domain.user.entity.User;
import com.puang.domain.user.repository.UserRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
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

class RoundServiceTest {

    private static final long START = 1_000_000L;

    private final MutableClock clock = new MutableClock(START);
    private RoomRepository roomRepository;
    private SseHub sseHub;
    private ScheduledExecutorService timer;
    private RoomService roomService;
    private RoundService roundService;
    private String code;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findById(anyLong())).thenAnswer(inv ->
                Optional.of(User.create("u" + inv.getArgument(0) + "@test.com", "pw", "user" + inv.getArgument(0))));
        roomRepository = new RoomRepository();
        sseHub = mock(SseHub.class);
        timer = mock(ScheduledExecutorService.class);
        when(timer.schedule(any(Runnable.class), anyLong(), any(TimeUnit.class)))
                .thenAnswer(inv -> (ScheduledFuture) mock(ScheduledFuture.class));

        roundService = new RoundService(roomRepository, sseHub, clock, timer);
        roomService = new RoomService(roomRepository, userRepository, sseHub, roundService, MapRepository.of());

        // Two players, 30 s rounds, game started.
        code = roomService.createRoom(1L, new RoomSettingsRequest(2, 30)).code();
        roomService.joinRoom(code, 2L);
        roomService.setReady(code, 2L, true);
        roomService.startGame(code, 1L);
    }

    @Test
    void startGameStartsRoundOneWithThinkingTimeAndDeadline() {
        RoundState round = round();
        assertThat(round.getNumber()).isEqualTo(1);
        assertThat(round.getThinkingEndsAt()).isEqualTo(START + 5_000);
        assertThat(round.getMoveDeadline()).isEqualTo(START + 5_000 + 30_000);

        RoundStartedPayload started = (RoundStartedPayload) lastEvent(GameEventType.ROUND_STARTED).payload();
        assertThat(started.thinkingEndsAt()).isEqualTo(START + 5_000);
        assertThat(started.moveDeadline()).isEqualTo(START + 35_000);
        verify(timer).schedule(any(Runnable.class), any(Long.class), any(TimeUnit.class));
    }

    @Test
    void actionsAreRejectedDuringThinkingTime() {
        assertError(() -> roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null), RoomErrorCode.THINKING_TIME);
    }

    @Test
    void onePlayerActsOncePerRound() {
        clock.set(START + 5_000);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);

        assertError(() -> roundService.act(code, 1L, ActionType.MOVE_BLOCK, () -> null), RoomErrorCode.ALREADY_ACTED);
        assertThat(round().getNumber()).isEqualTo(1);
    }

    @Test
    void failedActionDoesNotUseTheTurn() {
        clock.set(START + 5_000);
        assertThatThrownBy(() -> roundService.act(code, 1L, ActionType.MOVE_SELF, () -> {
            throw new IllegalStateException("blocked");
        })).isInstanceOf(IllegalStateException.class);

        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
        assertThat(round().hasActed(1L)).isTrue();
    }

    @Test
    void roundEndsEarlyWhenEveryoneActed() {
        clock.set(START + 6_000);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
        roundService.act(code, 2L, ActionType.MOVE_BLOCK, () -> null);

        RoundEndedPayload ended = (RoundEndedPayload) lastEvent(GameEventType.ROUND_ENDED).payload();
        assertThat(ended.notMoved()).isEmpty();
        RoundState round = round();
        assertThat(round.getNumber()).isEqualTo(2);
        assertThat(round.hasActed(1L)).isFalse();
        assertThat(round.getThinkingEndsAt()).isEqualTo(START + 6_000 + 5_000);
    }

    @Test
    void deadlineEndsRoundAndListsPlayersWhoDidNotMove() {
        clock.set(START + 5_000);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);

        clock.set(START + 35_000);
        roundService.onDeadline(code, 1);

        RoundEndedPayload ended = (RoundEndedPayload) lastEvent(GameEventType.ROUND_ENDED).payload();
        assertThat(ended.notMoved()).containsExactly(2L);
        assertThat(round().getNumber()).isEqualTo(2);
    }

    @Test
    void oldDeadlineOfARoundThatEndedEarlyIsIgnored() {
        clock.set(START + 5_000);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
        roundService.act(code, 2L, ActionType.MOVE_SELF, () -> null);
        assertThat(round().getNumber()).isEqualTo(2);

        roundService.onDeadline(code, 1);

        assertThat(round().getNumber()).isEqualTo(2);
    }

    @Test
    void blockMovesAreLimitedToTwoPerPlayer() {
        for (int round = 1; round <= 2; round++) {
            clock.set(round().getThinkingEndsAt());
            roundService.act(code, 1L, ActionType.MOVE_BLOCK, () -> null);
            roundService.act(code, 2L, ActionType.MOVE_SELF, () -> null);
        }
        assertThat(round().getBlockMovesLeft(1L)).isZero();
        assertThat(round().getBlockMovesLeft(2L)).isEqualTo(2);

        clock.set(round().getThinkingEndsAt());
        assertError(() -> roundService.act(code, 1L, ActionType.MOVE_BLOCK, () -> null),
                RoomErrorCode.NO_BLOCK_MOVES_LEFT);
        // Moving yourself is still allowed.
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
    }

    @Test
    void firstPlayerOnTheGoalFinishesFirstAndTheGameGoesOn() {
        GameRoom room = room();
        room.getBoard().getMap()[5][5] = (byte) 0b0100_0000; // goal tile
        clock.set(START + 5_000);

        roundService.act(code, 2L, ActionType.MOVE_SELF,
                () -> { room.getBoard().putPlayer(new RoomPlayer(2L, 5, 5)); return null; });

        PlayerFinishedPayload finished = (PlayerFinishedPayload) lastEvent(GameEventType.PLAYER_FINISHED).payload();
        assertThat(finished.userId()).isEqualTo(2L);
        assertThat(finished.rank()).isEqualTo(1);
        assertThat(room.getStatus()).isEqualTo(GameRoom.RoomStatus.PLAYING);
        assertThat(room.getRacingMemberIds()).containsExactly(1L);
    }

    @Test
    void gameEndsWithTheRankingWhenEveryoneReachedTheGoal() {
        GameRoom room = room();
        room.getBoard().getMap()[5][5] = (byte) 0b0100_0000; // goal tile
        clock.set(START + 5_000);
        roundService.act(code, 2L, ActionType.MOVE_SELF,
                () -> { room.getBoard().putPlayer(new RoomPlayer(2L, 5, 5)); return null; });
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
        assertThat(round().getNumber()).isEqualTo(2);

        // Round 2: only player 1 is still racing, so their move alone ends the round.
        clock.set(round().getThinkingEndsAt());
        assertError(() -> roundService.act(code, 2L, ActionType.MOVE_SELF, () -> null), RoomErrorCode.ALREADY_FINISHED);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);
        assertThat(round().getNumber()).isEqualTo(3);

        // Round 3: player 1 reaches the same goal; the finished player 2 does not block it.
        clock.set(round().getThinkingEndsAt());
        roundService.act(code, 1L, ActionType.MOVE_SELF,
                () -> { room.getBoard().putPlayer(new RoomPlayer(1L, 5, 5)); return null; });

        GameEndedPayload ended = (GameEndedPayload) lastEvent(GameEventType.GAME_ENDED).payload();
        assertThat(ended.ranking()).containsExactly(2L, 1L);
        assertThat(ended.winnerIds()).containsExactly(2L);
        assertThat(room.getStatus()).isEqualTo(GameRoom.RoomStatus.ENDED);
        assertError(() -> roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null), RoomErrorCode.GAME_NOT_PLAYING);
    }

    @Test
    void gameEndsWhenTheLastPlayerStillRacingLeaves() {
        GameRoom room = room();
        room.getBoard().getMap()[5][5] = (byte) 0b0100_0000; // goal tile
        clock.set(START + 5_000);
        roundService.act(code, 2L, ActionType.MOVE_SELF,
                () -> { room.getBoard().putPlayer(new RoomPlayer(2L, 5, 5)); return null; });

        roomService.leaveRoom(code, 1L);

        GameEndedPayload ended = (GameEndedPayload) lastEvent(GameEventType.GAME_ENDED).payload();
        assertThat(ended.ranking()).containsExactly(2L);
    }

    @Test
    void roundEndsWhenThePlayerWhoHadNotActedLeaves() {
        clock.set(START + 5_000);
        roundService.act(code, 1L, ActionType.MOVE_SELF, () -> null);

        roomService.leaveRoom(code, 2L);

        assertThat(round().getNumber()).isEqualTo(2);
    }

    @Test
    void snapshotCarriesRoundState() {
        clock.set(START + 5_000);
        roundService.act(code, 1L, ActionType.MOVE_BLOCK, () -> null);

        RoomSnapshotPayload.RoundInfo round = RoomSnapshotPayload.from(room()).round();
        assertThat(round.number()).isEqualTo(1);
        assertThat(round.actedUserIds()).containsExactly(1L);
        assertThat(round.blockMovesLeft()).containsEntry(1L, 1).containsEntry(2L, 2);
        assertThat(RoomSnapshotPayload.from(room()).ranking()).isEmpty();
    }

    private GameRoom room() {
        return roomRepository.findByCode(code).orElseThrow();
    }

    private RoundState round() {
        return room().getRoundState();
    }

    private GameEvent lastEvent(GameEventType type) {
        ArgumentCaptor<GameEvent> captor = ArgumentCaptor.forClass(GameEvent.class);
        verify(sseHub, atLeastOnce()).sendToRoom(captor.capture());
        List<GameEvent> events = captor.getAllValues().stream().filter(e -> e.type() == type).toList();
        assertThat(events).as("events of type " + type).isNotEmpty();
        return events.get(events.size() - 1);
    }

    private static void assertError(Runnable call, RoomErrorCode code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ProjectException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    /** A clock the test can move forward. */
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
