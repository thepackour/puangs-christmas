package com.puang.domain.player.dto;

import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.dto.event.TileChange;
import com.puang.domain.room.model.Direction;
import java.util.List;

/**
 * Result of pushing a movable block.
 *
 * @param path                cells the block passed, ending at {@code to}
 * @param hitWall             the breakable wall that was hit, with its new tile value; null if none
 * @param remainingBlockMoves block moves the caller has left in this game
 */
public record BlockMoveResponse(
        int blockId,
        Direction direction,
        Position from,
        Position to,
        List<Position> path,
        TileChange hitWall,
        int remainingBlockMoves
) {}
