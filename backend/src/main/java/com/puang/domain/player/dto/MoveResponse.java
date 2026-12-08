package com.puang.domain.player.dto;

import com.puang.domain.player.dto.MoveRequest.Direction;
import java.util.List;

public record MoveResponse(
        Long playerId,
        int startX,
        int startY,
        int endX,
        int endY,
        Direction direction,
        int remainingMoves,
        long seq,
        List<int[]> path
) {}
