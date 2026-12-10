package com.puang.domain.room.dto.event;

/**
 * Payload of BLOCK_MOVED.
 *
 * @param blockId              index of the block in the room
 * @param movedBy              user who moved the block
 * @param remainingBlockMoves  how many block moves {@code movedBy} has left in this game
 */
public record BlockMovedPayload(int blockId, Position from, Position to, Long movedBy, int remainingBlockMoves) {}
