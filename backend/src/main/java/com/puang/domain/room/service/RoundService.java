package com.puang.domain.room.service;

import com.puang.domain.room.dto.event.GameEndedPayload;
import com.puang.domain.room.dto.event.PlayerFinishedPayload;
import com.puang.domain.room.dto.event.RoundEndedPayload;
import com.puang.domain.room.dto.event.RoundStartedPayload;
import com.puang.domain.room.exception.RoomErrorCode;
import com.puang.domain.room.model.Board;
import com.puang.domain.room.model.GameRoom;
import com.puang.domain.room.model.Lobby;
import com.puang.domain.room.model.RoundState;
import com.puang.domain.room.repository.RoomRepository;
import com.puang.global.exception.ProjectException;
import com.puang.global.sse.GameEvent;
import com.puang.global.sse.GameEventType;
import com.puang.global.sse.SseHub;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Runs the rounds of a game.
 *
 * <pre>
 * GAME_STARTED
 *   -> ROUND_STARTED (5 s thinking time, then the round time from the room settings)
 *   -> each player acts once: move self or a movable block (PLAYER_MOVED / BLOCK_MOVED, sent by the move code)
 *   -> everyone acted, or the deadline passed
 *   -> ROUND_ENDED -> next ROUND_STARTED ...
 * A player whose move ends on a goal tile finishes: PLAYER_FINISHED with their rank (arrival order).
 * Finished players no longer act or block anyone. When every player has finished: GAME_ENDED with the ranking.
 * In a game that started with 2 or more players, the last one still racing does not play alone:
 * they take the last place right away (PLAYER_FINISHED) and the game ends. A solo game goes on until the goal.
 * </pre>
 *
 * Every change happens inside {@code synchronized (room)}, so actions are applied in the
 * order they reach the server. Each room has one timer for the deadline of its current round.
 * A timer only ends the round it was made for, so an old timer that fires after the round
 * already ended early does nothing.
 */
@Slf4j
@Service
public class RoundService {

    /** Thinking time at the start of every round. Actions are rejected until it is over. */
    public static final long THINKING_MILLIS = TimeUnit.SECONDS.toMillis(5);

    private final RoomRepository roomRepository;
    private final SseHub sseHub;
    private final Clock clock;
    private final ScheduledExecutorService timer;
    /** roomCode -> deadline timer of the current round */
    private final Map<String, ScheduledFuture<?>> deadlines = new ConcurrentHashMap<>();

    @Autowired
    public RoundService(RoomRepository roomRepository, SseHub sseHub) {
        this(roomRepository, sseHub, Clock.systemUTC(),
                Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "round-timer")));
    }

    /** For tests: a fixed clock and a timer the test controls. */
    RoundService(RoomRepository roomRepository, SseHub sseHub, Clock clock, ScheduledExecutorService timer) {
        this.roomRepository = roomRepository;
        this.sseHub = sseHub;
        this.clock = clock;
        this.timer = timer;
    }

    /** Kind of the one action a player can take in a round. */
    public enum ActionType {
        /** Slide the player's own character. */
        MOVE_SELF,
        /** Push a movable block. Limited to {@link RoundState#BLOCK_MOVES_PER_PLAYER} per player per game. */
        MOVE_BLOCK
    }

    /**
     * Starts round 1. Called by {@link RoomService#startGame} right after GAME_STARTED,
     * while it holds the room lock.
     */
    public void startFirstRound(GameRoom room) {
        synchronized (room) {
            startNextRound(room);
        }
    }

    /**
     * Runs one player action as the player's action of this round.
     * <ol>
     *   <li>Checks that the game is running, the thinking time is over, the player has not acted yet,
     *       and (for a block move) has block moves left. Throws {@link ProjectException} otherwise.</li>
     *   <li>Runs {@code action}: the move code that changes positions/tiles in the room and sends
     *       PLAYER_MOVED or BLOCK_MOVED. If it throws, the player keeps their action.</li>
     *   <li>Marks the player as acted (and uses one block move).</li>
     *   <li>If the player now stands on a goal tile, they finish: PLAYER_FINISHED with their rank.
     *       If that was the last player still racing, GAME_ENDED with the ranking.</li>
     *   <li>Otherwise, if every player still racing acted, the round ends early and the next one starts.</li>
     * </ol>
     * The whole thing runs under the room lock, so requests are handled in arrival order.
     *
     * @return what {@code action} returned
     */
    public <T> T act(String roomCode, Long userId, ActionType type, Supplier<T> action) {
        GameRoom room = getRoom(roomCode);
        synchronized (room) {
            checkCanAct(room, userId, type);
            T result = action.get();

            RoundState round = room.getRoundState();
            round.markActed(userId);
            if (type == ActionType.MOVE_BLOCK) {
                round.useBlockMove(userId);
            }

            Board board = room.getBoard();
            if (type == ActionType.MOVE_SELF && board.isOnGoal(userId)) {
                int rank = board.markFinished(userId);
                send(room, GameEventType.PLAYER_FINISHED, new PlayerFinishedPayload(userId, rank));
            }
            continueOrEnd(room);
            return result;
        }
    }

    /**
     * Checks if a player may act now, without acting. Throws {@link ProjectException} if not.
     * The move code can call this to fail fast before computing a move.
     */
    public void checkCanAct(GameRoom room, Long userId, ActionType type) {
        synchronized (room) {
            RoundState round = room.getRoundState();
            if (room.getStatus() != GameRoom.RoomStatus.PLAYING) {
                throw new ProjectException(RoomErrorCode.GAME_NOT_PLAYING);
            }
            if (!room.getLobby().isMember(userId)) {
                throw new ProjectException(RoomErrorCode.NOT_ROOM_MEMBER);
            }
            if (round.isThinking(now())) {
                throw new ProjectException(RoomErrorCode.THINKING_TIME);
            }
            if (room.getBoard().isFinished(userId)) {
                throw new ProjectException(RoomErrorCode.ALREADY_FINISHED);
            }
            if (round.hasActed(userId)) {
                throw new ProjectException(RoomErrorCode.ALREADY_ACTED);
            }
            if (type == ActionType.MOVE_BLOCK && round.getBlockMovesLeft(userId) <= 0) {
                throw new ProjectException(RoomErrorCode.NO_BLOCK_MOVES_LEFT);
            }
        }
    }

    /**
     * Called by {@link RoomService#leaveRoom} after a player left a running game.
     * The others should not wait for the player who left.
     */
    public void onPlayerLeft(GameRoom room) {
        synchronized (room) {
            if (room.getStatus() != GameRoom.RoomStatus.PLAYING) {
                return;
            }
            Lobby lobby = room.getLobby();
            if (lobby.isEmpty()) {
                cancelTimer(room.getCode());
            } else {
                continueOrEnd(room);
            }
        }
    }

    /** Stops the timer of a room that was deleted. */
    public void cancelTimer(String roomCode) {
        ScheduledFuture<?> f = deadlines.remove(roomCode);
        if (f != null) {
            f.cancel(false);
        }
    }

    /**
     * Timer callback: ends {@code round} of the room if it is still the current round.
     * Package-private so tests can fire a deadline without waiting.
     */
    void onDeadline(String roomCode, int round) {
        GameRoom room = roomRepository.findByCode(roomCode).orElse(null);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (room.getStatus() != GameRoom.RoomStatus.PLAYING || room.getRoundState().getNumber() != round) {
                return; // The round already ended early, or the game is over.
            }
            endRoundAndContinue(room);
        }
    }

    // ---- inside the room lock ----

    /**
     * Ends the game if nobody is racing anymore, otherwise ends the round early
     * once every player still racing has acted.
     * If only one player is left racing in a game that started with others, they take the last place.
     */
    private void continueOrEnd(GameRoom room) {
        List<Long> racing = room.getRacingMemberIds();
        if (racing.size() == 1 && room.getPlayersAtStart() >= 2) {
            Long last = racing.get(0);
            int rank = room.getBoard().markFinished(last);
            send(room, GameEventType.PLAYER_FINISHED, new PlayerFinishedPayload(last, rank));
            racing = List.of();
        }
        if (racing.isEmpty()) {
            endGame(room);
        } else if (room.getRoundState().allActed(racing)) {
            endRoundAndContinue(room);
        }
    }

    private void startNextRound(GameRoom room) {
        long thinkingEndsAt = now() + THINKING_MILLIS;
        long moveDeadline = thinkingEndsAt + TimeUnit.SECONDS.toMillis(room.getSettings().roundTimeSeconds());
        RoundState round = room.getRoundState();
        round.begin(thinkingEndsAt, moveDeadline);
        send(room, GameEventType.ROUND_STARTED, new RoundStartedPayload(thinkingEndsAt, moveDeadline));
        scheduleDeadline(room.getCode(), round.getNumber(), moveDeadline - now());
    }

    private void endRoundAndContinue(GameRoom room) {
        cancelTimer(room.getCode());
        send(room, GameEventType.ROUND_ENDED, new RoundEndedPayload(room.getRoundState().notActed(room.getRacingMemberIds())));
        startNextRound(room);
    }

    private void endGame(GameRoom room) {
        cancelTimer(room.getCode());
        room.end();
        send(room, GameEventType.GAME_ENDED, GameEndedPayload.of(room.getBoard().getFinishOrder()));
    }

    private void scheduleDeadline(String roomCode, int round, long delayMillis) {
        ScheduledFuture<?> f = timer.schedule(() -> {
            try {
                onDeadline(roomCode, round);
            } catch (RuntimeException e) {
                log.error("Round deadline failed: room={}, round={}", roomCode, round, e);
            }
        }, Math.max(0, delayMillis), TimeUnit.MILLISECONDS);
        ScheduledFuture<?> old = deadlines.put(roomCode, f);
        if (old != null) {
            old.cancel(false);
        }
    }

    private GameRoom getRoom(String code) {
        String key = code == null ? "" : code.trim().toUpperCase();
        return roomRepository.findByCode(key)
                .orElseThrow(() -> new ProjectException(RoomErrorCode.ROOM_NOT_FOUND));
    }

    private void send(GameRoom room, GameEventType type, Object payload) {
        sseHub.sendToRoom(GameEvent.of(type, room.getCode(), room.getRoundState().getNumber(), payload));
    }

    private long now() {
        return clock.millis();
    }

    @PreDestroy
    void shutdown() {
        timer.shutdownNow();
    }
}
