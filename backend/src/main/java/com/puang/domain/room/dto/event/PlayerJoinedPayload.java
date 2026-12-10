package com.puang.domain.room.dto.event;

/** Payload of PLAYER_JOINED. {@code colorIndex} is 0-3 (also the spawn corner). */
public record PlayerJoinedPayload(Long userId, Position position, String nickname, int colorIndex) {}
