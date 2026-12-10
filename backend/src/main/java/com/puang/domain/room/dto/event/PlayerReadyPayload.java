package com.puang.domain.room.dto.event;

/** Payload of PLAYER_READY. */
public record PlayerReadyPayload(Long userId, boolean ready) {}
