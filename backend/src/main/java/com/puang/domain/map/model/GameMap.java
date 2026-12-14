package com.puang.domain.map.model;

import java.util.List;

/**
 * A premade 16x16 map loaded from resources/maps/*.json (see maps/README.md).
 *
 * @param id            file id, e.g. "map-01"
 * @param name          English name shown in the app
 * @param tiles         tiles[y][x], one byte each. Copy before changing it (see {@link #copyTiles()})
 * @param goal          goal position
 * @param spawns        start positions of player slots 0-3 (top-left, top-right, bottom-left, bottom-right)
 * @param movableBlocks start positions of movable blocks
 */
public record GameMap(
        String id,
        String name,
        byte[][] tiles,
        Point goal,
        List<Point> spawns,
        List<Point> movableBlocks
) {

    public record Point(int x, int y) {}

    /** A fresh copy of the tiles, because a game changes them (breakable walls). */
    public byte[][] copyTiles() {
        byte[][] copy = new byte[tiles.length][];
        for (int y = 0; y < tiles.length; y++) {
            copy[y] = tiles[y].clone();
        }
        return copy;
    }
}
