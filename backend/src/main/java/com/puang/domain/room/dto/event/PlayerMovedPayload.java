package com.puang.domain.room.dto.event;

/** Payload of PLAYER_MOVED. */
public record PlayerMovedPayload(Long userId, Position from, Position to) {}
