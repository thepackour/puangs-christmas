package com.puang.domain.map.service;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.model.GameMap.Point;
import com.puang.global.util.TileCodec;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * Finds the fewest moves from a cell to the goal with the Ricochet-style slide of
 * {@code Board.slide}: a player slides until a wall, a breakable wall, a movable block or
 * the map edge stops it, and passes over the goal unless it stops there.
 *
 * <p>Simplified like the min-move numbers in maps/README.md: other players are ignored,
 * movable blocks never move, and breakable walls never break.
 */
public final class MapSolver {

    /** Returned when the goal can't be reached. */
    public static final int UNREACHABLE = -1;

    private static final int[] DX = {0, 0, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0};

    private MapSolver() {}

    /** Fewest moves for each spawn of the map, in spawn order. */
    public static int[] minMovesFromSpawns(GameMap map) {
        return map.spawns().stream().mapToInt(s -> minMoves(map, s)).toArray();
    }

    /** Fewest moves from {@code start} to stop on the goal, or {@link #UNREACHABLE}. */
    public static int minMoves(GameMap map, Point start) {
        Point goal = map.goal();
        return distances(map.tiles(), map.movableBlocks(), start)[goal.y()][goal.x()];
    }

    /**
     * Fewest moves from {@code start} to stop on each cell, {@link #UNREACHABLE} where no move stops.
     * The goal tile is passed over like an empty one, so where the goal goes does not change this.
     */
    public static int[][] distances(byte[][] tiles, List<Point> movableBlocks, Point start) {
        int height = tiles.length;
        int width = tiles[0].length;
        boolean[][] blocked = blockedCells(tiles, movableBlocks);

        int[][] dist = new int[height][width];
        for (int[] row : dist) {
            Arrays.fill(row, UNREACHABLE);
        }
        Deque<Point> queue = new ArrayDeque<>();
        dist[start.y()][start.x()] = 0;
        queue.add(start);

        while (!queue.isEmpty()) {
            Point cur = queue.poll();
            for (int d = 0; d < 4; d++) {
                Point stop = slide(blocked, cur, DX[d], DY[d]);
                if (dist[stop.y()][stop.x()] == UNREACHABLE) {
                    dist[stop.y()][stop.x()] = dist[cur.y()][cur.x()] + 1;
                    queue.add(stop);
                }
            }
        }
        return dist;
    }

    /** Cells a slide can't enter: anything but empty and goal tiles, plus movable blocks. */
    private static boolean[][] blockedCells(byte[][] tiles, List<Point> movableBlocks) {
        boolean[][] blocked = new boolean[tiles.length][tiles[0].length];
        for (int y = 0; y < tiles.length; y++) {
            for (int x = 0; x < tiles[y].length; x++) {
                byte tile = tiles[y][x];
                blocked[y][x] = !TileCodec.isEmpty(tile) && !TileCodec.isGoal(tile);
            }
        }
        movableBlocks.forEach(b -> blocked[b.y()][b.x()] = true);
        return blocked;
    }

    private static Point slide(boolean[][] blocked, Point from, int dx, int dy) {
        int x = from.x();
        int y = from.y();
        while (true) {
            int nx = x + dx;
            int ny = y + dy;
            if (ny < 0 || ny >= blocked.length || nx < 0 || nx >= blocked[ny].length || blocked[ny][nx]) {
                return (x == from.x() && y == from.y()) ? from : new Point(x, y);
            }
            x = nx;
            y = ny;
        }
    }
}
