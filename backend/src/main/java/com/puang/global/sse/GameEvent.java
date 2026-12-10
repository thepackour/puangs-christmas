package com.puang.global.sse;

/**
 * Body of one SSE event ("data:" line, serialized as JSON).
 *
 * @param type       event type, same as the "event:" line
 * @param roomCode   room the event belongs to
 * @param round      current round of the room when the event was made
 * @param serverTime server clock in epoch milliseconds, so the app can correct its countdowns
 * @param payload    type-specific data (see domain/room/dto/event)
 */
public record GameEvent(
        GameEventType type,
        String roomCode,
        int round,
        long serverTime,
        Object payload
) {

    public static GameEvent of(GameEventType type, String roomCode, int round, Object payload) {
        return new GameEvent(type, roomCode, round, System.currentTimeMillis(), payload);
    }
}
