package com.puang.global.sse;

/**
 * Event names sent over SSE. The name is also written to the "event:" line,
 * so the app can switch on it without parsing the JSON first.
 */
public enum GameEventType {
    /** Full room state. Always the first event after (re)connecting. */
    SNAPSHOT,
    PLAYER_JOINED,
    PLAYER_LEFT,
    GAME_STARTED,
    ROUND_STARTED,
    PLAYER_MOVED,
    BLOCK_MOVED,
    ROUND_ENDED,
    GAME_ENDED
}
