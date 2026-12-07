package com.puang.domain.room.dto.event;

/**
 * Payload of ROUND_STARTED. Times are epoch milliseconds (server clock).
 *
 * @param thinkingEndsAt when the 5-second thinking time ends and moves are accepted
 * @param moveDeadline   when the round ends even if not everyone has moved
 */
public record RoundStartedPayload(long thinkingEndsAt, long moveDeadline) {}
