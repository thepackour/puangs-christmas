package com.puang.domain.room.model;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;

/**
 * Round progress of a game: round number, deadlines, who acted, block moves left.
 * Not thread-safe: use only while holding {@code synchronized (room)} on the owning {@link GameRoom}.
 */
public class RoundState {

    /** How many times one player can move a movable block in one game. */
    public static final int BLOCK_MOVES_PER_PLAYER = 2;

    /** 0 in the waiting room, 1 is the first round. */
    @Getter
    private int number;
    /** Epoch millis when the thinking time ends and actions are accepted. */
    @Getter
    private long thinkingEndsAt;
    /** Epoch millis when the round ends even if not everyone has acted. */
    @Getter
    private long moveDeadline;
    /** Players who already used their one action this round. */
    private final Set<Long> acted = new HashSet<>();
    /** userId -> block moves left in this game. */
    private final Map<Long, Integer> blockMovesLeft = new HashMap<>();

    /** Back to round 0 and gives every player {@link #BLOCK_MOVES_PER_PLAYER} block moves. */
    public void reset(Collection<Long> userIds) {
        number = 0;
        thinkingEndsAt = 0;
        moveDeadline = 0;
        acted.clear();
        blockMovesLeft.clear();
        userIds.forEach(id -> blockMovesLeft.put(id, BLOCK_MOVES_PER_PLAYER));
    }

    /** Moves to the next round and clears who acted. */
    public void begin(long thinkingEndsAt, long moveDeadline) {
        number++;
        this.thinkingEndsAt = thinkingEndsAt;
        this.moveDeadline = moveDeadline;
        acted.clear();
    }

    public boolean isThinking(long now) {
        return now < thinkingEndsAt;
    }

    public boolean hasActed(Long userId) {
        return acted.contains(userId);
    }

    public void markActed(Long userId) {
        acted.add(userId);
    }

    /** True when every one of {@code userIds} acted this round. */
    public boolean allActed(Collection<Long> userIds) {
        return acted.containsAll(userIds);
    }

    /** Those of {@code userIds} who have not acted, in the given order. */
    public List<Long> notActed(List<Long> userIds) {
        return userIds.stream().filter(id -> !acted.contains(id)).toList();
    }

    public int getBlockMovesLeft(Long userId) {
        return blockMovesLeft.getOrDefault(userId, 0);
    }

    /** Uses one block move. Check {@link #getBlockMovesLeft} first. */
    public void useBlockMove(Long userId) {
        blockMovesLeft.computeIfPresent(userId, (id, left) -> Math.max(0, left - 1));
    }

    /** Forgets a player who left. */
    public void remove(Long userId) {
        acted.remove(userId);
        blockMovesLeft.remove(userId);
    }
}
