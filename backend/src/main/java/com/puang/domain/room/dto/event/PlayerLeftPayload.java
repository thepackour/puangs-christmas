package com.puang.domain.room.dto.event;

/** Payload of PLAYER_LEFT. {@code hostId} is the host after the player left (changes if the host left). */
public record PlayerLeftPayload(Long userId, Long hostId) {}
