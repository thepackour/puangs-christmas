package com.puang.domain.room.model;

/** Position of one player on the board. Replaced with a new record when the player moves. */
public record RoomPlayer(Long userId, int x, int y) {}
