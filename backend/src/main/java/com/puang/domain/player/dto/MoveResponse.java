package com.puang.domain.player.dto;

import com.puang.domain.room.dto.event.Position;
import com.puang.domain.room.dto.event.TileChange;
import com.puang.domain.room.model.Direction;
import java.util.List;

/**
 * Result of moving the caller's own character.
 *
 * @param path        cells passed, ending at {@code to}
 * @param hitWall     the breakable wall that was hit, with its new tile value; null if none
 * @param reachedGoal true if the player stopped on the goal and won
 */
public record MoveResponse(
        Long userId,
        Direction direction,
        Position from,
        Position to,
        List<Position> path,
        TileChange hitWall,
        boolean reachedGoal
) {}
