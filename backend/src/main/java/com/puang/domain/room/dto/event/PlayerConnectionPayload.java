package com.puang.domain.room.dto.event;

/** Payload of PLAYER_CONNECTION. {@code connected} is false when the player's app lost its connection. */
public record PlayerConnectionPayload(Long userId, boolean connected) {}
