package com.puang.domain.map.service;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.model.GameMap.Point;
import com.puang.global.util.TileCodec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Makes random 16x16 maps for the "Random" map option.
 *
 * <ol>
 *   <li>Spawns are the four corners, like the premade maps.</li>
 *   <li>Obstacles and movable blocks are placed on the top half and copied to the bottom half
 *       rotated by 180 degrees, so every corner sees the same map.</li>
 *   <li>The goal is picked last, near the center (x and y between {@value #GOAL_MIN} and
 *       {@value #GOAL_MAX}), among the cells where every spawn can stop in
 *       {@value #MIN_MOVES}-{@value #MAX_MOVES} moves with at most {@value #MAX_MOVE_GAP} move between
 *       spawns (see {@link #isFair}). A slide passes over the goal tile, so putting it there
 *       does not change those move counts. A cell also counts if one more obstacle next to it
 *       (and its mirror) makes it fair; that obstacle is then added, like the bush beside the
 *       goal of the premade maps.</li>
 *   <li>If no cell fits, the obstacles are thrown away and made again, up to {@value #MAX_ATTEMPTS}
 *       times. About 1 try in 60 fits, so a map takes about 20 ms.</li>
 * </ol>
 */
@Slf4j
@Component
public class MapGenerator {

    /** Map id the host picks for a random map. */
    public static final String RANDOM_ID = "random";
    /** Name shown in the app's map picker. */
    public static final String RANDOM_NAME = "Random";

    public static final int SIZE = 16;
    public static final int MIN_MOVES = 5;
    public static final int MAX_MOVES = 8;
    public static final int MAX_MOVE_GAP = 1;
    public static final int MAX_ATTEMPTS = 1000;

    static final int GOAL_MIN = 5;
    static final int GOAL_MAX = 10;
    /** Obstacle cells on one half; the whole map gets twice as many (about 12-18% of it). */
    static final int MIN_OBSTACLES_PER_HALF = 15;
    static final int MAX_OBSTACLES_PER_HALF = 23;
    static final int BLOCKS_PER_HALF = 2;
    static final int BREAKABLE_DURABILITY = 2;
    /**
     * Share of obstacles (in percent) put around the center, where the goal goes. More obstacles
     * there means more cells a slide can stop on, so a fair goal cell is found more often.
     */
    static final int CENTER_PERCENT = 50;

    private static final byte EMPTY = TileCodec.of(TileCodec.EMPTY, 0);
    private static final byte SMALL_TREE = TileCodec.of(TileCodec.WALL, 0);
    private static final byte BIG_TREE = TileCodec.of(TileCodec.WALL, 1);
    private static final byte SMALL_BUSH = TileCodec.of(TileCodec.WALL, 2);
    private static final byte BIG_BUSH_LEFT = TileCodec.of(TileCodec.WALL, 3);
    private static final byte BIG_BUSH_RIGHT = TileCodec.of(TileCodec.WALL, 4);
    private static final byte ICE = TileCodec.of(TileCodec.BREAKABLE, BREAKABLE_DURABILITY);
    private static final byte GOAL = TileCodec.of(TileCodec.GOAL, 0);

    /** Obstacles used to stop slides on the goal (single cell, never breaks). */
    private static final byte[] STOPPERS = {SMALL_TREE, BIG_TREE, SMALL_BUSH};
    private static final int[][] SIDES = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private static final List<Point> CORNERS = List.of(
            new Point(0, 0), new Point(SIZE - 1, 0), new Point(0, SIZE - 1), new Point(SIZE - 1, SIZE - 1));

    /** A new fair random map, or empty if none was found in {@value #MAX_ATTEMPTS} tries. */
    public Optional<GameMap> generate() {
        return generate(ThreadLocalRandom.current().nextLong());
    }

    /** Same as {@link #generate()}, but the same seed always gives the same map. */
    public Optional<GameMap> generate(long seed) {
        Random random = new Random(seed);
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            Optional<GameMap> map = build(random);
            if (map.isPresent()) {
                log.info("Random map from seed {} after {} tries", seed, attempt);
                return map;
            }
        }
        log.warn("No fair random map from seed {} in {} tries", seed, MAX_ATTEMPTS);
        return Optional.empty();
    }

    /**
     * What the waiting room shows while "Random" is picked: an empty map with corner spawns.
     * The real map is made when the game starts.
     */
    public static GameMap placeholder() {
        return new GameMap(RANDOM_ID, RANDOM_NAME, new byte[SIZE][SIZE], null, CORNERS, List.of());
    }

    /** True if every spawn reaches the goal in MIN_MOVES-MAX_MOVES moves, at most MAX_MOVE_GAP apart. */
    public static boolean isFair(GameMap map) {
        int[] moves = MapSolver.minMovesFromSpawns(map);
        int min = Arrays.stream(moves).min().orElse(MapSolver.UNREACHABLE);
        int max = Arrays.stream(moves).max().orElse(MapSolver.UNREACHABLE);
        return isFair(min, max);
    }

    private static boolean isFair(int minMoves, int maxMoves) {
        // UNREACHABLE is negative, so an unreachable spawn fails the first check.
        return minMoves >= MIN_MOVES && maxMoves <= MAX_MOVES && maxMoves - minMoves <= MAX_MOVE_GAP;
    }

    /** One try: random obstacles and blocks, then a fair goal cell. Empty if no cell is fair. */
    Optional<GameMap> build(Random random) {
        byte[][] tiles = new byte[SIZE][SIZE];
        // Cells that must stay empty on both halves.
        boolean[][] reserved = new boolean[SIZE][SIZE];
        CORNERS.forEach(c -> reserve(reserved, c.x(), c.y()));

        int obstacles = between(random, MIN_OBSTACLES_PER_HALF, MAX_OBSTACLES_PER_HALF);
        int placed = 0;
        // Plenty of tries; a crowded half just ends up with a few obstacles less.
        for (int tries = 0; placed < obstacles && tries < obstacles * 20; tries++) {
            boolean center = random.nextInt(100) < CENTER_PERCENT;
            int x = center ? between(random, GOAL_MIN - 2, GOAL_MAX + 2) : random.nextInt(SIZE);
            int y = center ? between(random, GOAL_MIN - 1, SIZE / 2 - 1) : random.nextInt(SIZE / 2);
            if (!isFree(tiles, reserved, x, y)) {
                continue;
            }
            int roll = random.nextInt(100);
            if (roll < 15) {
                // Big bush: two cells wide, needs the cell on its right too.
                if (x + 1 < SIZE && isFree(tiles, reserved, x + 1, y)) {
                    placeBigBush(tiles, x, y);
                    placed += 2;
                }
                continue;
            }
            byte tile;
            if (roll < 40) {
                tile = SMALL_TREE;
            } else if (roll < 55) {
                tile = BIG_TREE;
            } else if (roll < 75) {
                tile = SMALL_BUSH;
            } else {
                tile = ICE;
            }
            setMirrored(tiles, x, y, tile);
            placed++;
        }

        List<Point> top = new ArrayList<>();
        for (int tries = 0; top.size() < BLOCKS_PER_HALF && tries < 200; tries++) {
            Point p = new Point(random.nextInt(SIZE), random.nextInt(SIZE / 2));
            if (isFree(tiles, reserved, p.x(), p.y()) && !top.contains(p)) {
                top.add(p);
            }
        }
        List<Point> blocks = new ArrayList<>(top);
        top.forEach(p -> blocks.add(mirror(p)));

        List<GoalOption> options = fairGoalOptions(tiles, reserved, blocks);
        if (options.isEmpty()) {
            return Optional.empty();
        }
        GoalOption pick = options.get(random.nextInt(options.size()));
        if (pick.stopper() != null) {
            setMirrored(tiles, pick.stopper().x(), pick.stopper().y(), STOPPERS[random.nextInt(STOPPERS.length)]);
        }
        Point goal = pick.goal();
        tiles[goal.y()][goal.x()] = GOAL;
        return Optional.of(new GameMap(RANDOM_ID, RANDOM_NAME, tiles, goal, CORNERS, List.copyOf(blocks)));
    }

    /** A fair goal cell, and the obstacle next to it that makes it fair (null if none is needed). */
    private record GoalOption(Point goal, Point stopper) {}

    /**
     * Every fair way to put the goal near the center: on a cell as the map is, or on a cell
     * with one new obstacle (and its mirror) right next to it, so a slide can stop there.
     */
    private static List<GoalOption> fairGoalOptions(byte[][] tiles, boolean[][] reserved, List<Point> blocks) {
        List<GoalOption> options = new ArrayList<>();
        fairGoalCells(tiles, blocks).forEach(g -> options.add(new GoalOption(g, null)));

        List<Point> tried = new ArrayList<>();
        for (int y = GOAL_MIN; y <= GOAL_MAX; y++) {
            for (int x = GOAL_MIN; x <= GOAL_MAX; x++) {
                for (int[] d : SIDES) {
                    Point s = new Point(x + d[0], y + d[1]);
                    if (tried.contains(s) || !isFree(tiles, reserved, s.x(), s.y()) || blocks.contains(s)
                            || blocks.contains(mirror(s))) {
                        continue;
                    }
                    tried.add(s);
                    Point m = mirror(s);
                    tiles[s.y()][s.x()] = SMALL_TREE;
                    tiles[m.y()][m.x()] = SMALL_TREE;
                    // Only the cells next to the new obstacle are new places to stop.
                    for (Point g : fairGoalCells(tiles, blocks)) {
                        if (Math.abs(g.x() - s.x()) + Math.abs(g.y() - s.y()) == 1) {
                            options.add(new GoalOption(g, s));
                        }
                    }
                    tiles[s.y()][s.x()] = EMPTY;
                    tiles[m.y()][m.x()] = EMPTY;
                }
            }
        }
        return options;
    }

    /** Empty cells near the center where the goal would make the map fair. */
    private static List<Point> fairGoalCells(byte[][] tiles, List<Point> blocks) {
        List<int[][]> dists = CORNERS.stream().map(c -> MapSolver.distances(tiles, blocks, c)).toList();
        List<Point> cells = new ArrayList<>();
        for (int y = GOAL_MIN; y <= GOAL_MAX; y++) {
            for (int x = GOAL_MIN; x <= GOAL_MAX; x++) {
                if (tiles[y][x] != EMPTY || blocks.contains(new Point(x, y))) {
                    continue;
                }
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                for (int[][] dist : dists) {
                    min = Math.min(min, dist[y][x]);
                    max = Math.max(max, dist[y][x]);
                }
                if (isFair(min, max)) {
                    cells.add(new Point(x, y));
                }
            }
        }
        return cells;
    }

    /** Puts a big bush at (x, y)-(x+1, y) and its mirror. The mirror's left half is the cell further left. */
    private static void placeBigBush(byte[][] tiles, int x, int y) {
        tiles[y][x] = BIG_BUSH_LEFT;
        tiles[y][x + 1] = BIG_BUSH_RIGHT;
        Point left = mirror(new Point(x + 1, y));
        Point right = mirror(new Point(x, y));
        tiles[left.y()][left.x()] = BIG_BUSH_LEFT;
        tiles[right.y()][right.x()] = BIG_BUSH_RIGHT;
    }

    private static void setMirrored(byte[][] tiles, int x, int y, byte tile) {
        Point m = mirror(new Point(x, y));
        tiles[y][x] = tile;
        tiles[m.y()][m.x()] = tile;
    }

    /** True if (x, y) and its mirror are both empty and not reserved. */
    private static boolean isFree(byte[][] tiles, boolean[][] reserved, int x, int y) {
        Point m = mirror(new Point(x, y));
        return !reserved[y][x] && !reserved[m.y()][m.x()]
                && tiles[y][x] == EMPTY && tiles[m.y()][m.x()] == EMPTY;
    }

    private static void reserve(boolean[][] reserved, int x, int y) {
        Point m = mirror(new Point(x, y));
        reserved[y][x] = true;
        reserved[m.y()][m.x()] = true;
    }

    /** The cell rotated 180 degrees around the map center. */
    static Point mirror(Point p) {
        return new Point(SIZE - 1 - p.x(), SIZE - 1 - p.y());
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }
}
