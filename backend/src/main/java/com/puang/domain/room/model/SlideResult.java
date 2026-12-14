package com.puang.domain.room.model;

import java.util.List;

/**
 * Result of {@link Board#slide}.
 *
 * @param path        cells passed, in order, ending at the stop cell. Empty if it could not move at all
 * @param endX        x where it stopped
 * @param endY        y where it stopped
 * @param hitWall     the breakable wall it ran into, with the tile value after the hit
 *                    (0 if the wall broke). null if it did not hit a breakable wall
 */
public record SlideResult(List<Cell> path, int endX, int endY, TileHit hitWall) {

    public record Cell(int x, int y) {}

    /** A breakable wall that was hit, and its tile value after the hit. */
    public record TileHit(int x, int y, int tile) {}

    /** True if nothing changed: it did not move and did not hit a breakable wall. */
    public boolean isNoop() {
        return path.isEmpty() && hitWall == null;
    }
}
