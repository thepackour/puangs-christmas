package com.puang.domain.room.dto.event;

/**
 * Payload of PLAYER_FINISHED: a player stopped on a goal tile.
 * The game goes on for the others until everyone has finished.
 *
 * @param userId the player who reached the goal
 * @param rank   their place, 1 for the first to arrive
 */
public record PlayerFinishedPayload(Long userId, int rank) {}
