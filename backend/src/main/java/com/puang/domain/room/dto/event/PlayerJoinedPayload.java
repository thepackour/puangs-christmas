package com.puang.domain.room.dto.event;

/** Payload of PLAYER_JOINED. */
public record PlayerJoinedPayload(Long userId, Position position) {}
