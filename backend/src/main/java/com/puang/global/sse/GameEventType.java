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
    /** A player pressed or cancelled ready in the waiting room. */
    PLAYER_READY,
    /** The host changed max players or round time. */
    ROOM_SETTINGS_CHANGED,
    /** A player's app lost or got back its connection. The player stays in the room. */
    PLAYER_CONNECTION,
    GAME_STARTED,
    ROUND_STARTED,
    PLAYER_MOVED,
    BLOCK_MOVED,
    /** A player stopped on a goal tile and got their rank. The game goes on for the others. */
    PLAYER_FINISHED,
    ROUND_ENDED,
    GAME_ENDED,
    /** A player pressed Replay after the game: the room is a waiting room again. */
    ROOM_RESET
}
