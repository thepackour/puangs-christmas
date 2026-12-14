package com.puang.domain.room.dto.event;

/**
 * Payload of BLOCK_MOVED.
 *
 * @param blockId              index of the block in the room
 * @param movedBy              user who moved the block
 * @param remainingBlockMoves  how many block moves {@code movedBy} has left in this game
 * @param hitWall              the breakable wall the block ran into, with its new tile value; null if none
 */
public record BlockMovedPayload(int blockId, Position from, Position to, Long movedBy, int remainingBlockMoves,
                                TileChange hitWall) {

    public BlockMovedPayload(int blockId, Position from, Position to, Long movedBy, int remainingBlockMoves) {
        this(blockId, from, to, movedBy, remainingBlockMoves, null);
    }
}
