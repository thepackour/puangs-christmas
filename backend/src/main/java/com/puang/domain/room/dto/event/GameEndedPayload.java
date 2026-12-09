package com.puang.domain.room.dto.event;

import java.util.List;

/**
 * Payload of GAME_ENDED.
 * The first player whose move reaches the server and ends on a goal wins, so this holds one id.
 * Kept as a list so a shared win or "no winner" can be added later without changing the app model.
 */
public record GameEndedPayload(List<Long> winnerIds) {}
