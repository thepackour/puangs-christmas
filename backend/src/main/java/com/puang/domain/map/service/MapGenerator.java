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
 *   <li>Obstacles go anywhere on the map, about {@value #CENTER_PERCENT}% of them around the
 *       center. More obstacles there means more cells a slide can stop on near the goal.</li>
 *   <li>Movable blocks go on random empty cells.</li>
 *   <li>The goal is picked last, near the center (x and y between {@value #GOAL_MIN} and
 *       {@value #GOAL_MAX}), among the cells where every spawn can stop in
 *       {@value #MIN_MOVES}-{@value #MAX_MOVES} moves with at most {@value #MAX_MOVE_GAP} move between
 *       spawns (see {@link #isFair}). A slide passes over the goal tile, so putting it there
 *       does not change those move counts.</li>
 *   <li>If no cell fits, the map is thrown away and made again, up to {@value #MAX_ATTEMPTS} times.</li>
 * </ol>
 *
 * <p>The map is not symmetric, so fairness comes only from the move-count check. Measured on
 * 500 maps: about 1.5% of tries fit, a try takes about 0.03 ms, so a map takes about 67 tries
 * (about 2 ms); 99% of maps need fewer than 300 tries.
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
    /** Obstacle cells on the whole map (about 12-18% of it). */
    static final int MIN_OBSTACLES = 30;
    static final int MAX_OBSTACLES = 46;
    static final int MOVABLE_BLOCKS = 4;
    static final int BREAKABLE_DURABILITY = 2;
    /** Share of obstacles (in percent) put around the center, where the goal goes. */
    static final int CENTER_PERCENT = 50;
    /** The "around the center" area for those obstacles: x and y in this range. */
    static final int CENTER_AREA_MIN = GOAL_MIN - 2;
    static final int CENTER_AREA_MAX = GOAL_MAX + 2;

    private static final byte EMPTY = TileCodec.of(TileCodec.EMPTY, 0);
    private static final byte SMALL_TREE = TileCodec.of(TileCodec.WALL, 0);
    private static final byte BIG_TREE = TileCodec.of(TileCodec.WALL, 1);
    private static final byte SMALL_BUSH = TileCodec.of(TileCodec.WALL, 2);
    private static final byte BIG_BUSH_LEFT = TileCodec.of(TileCodec.WALL, 3);
    private static final byte BIG_BUSH_RIGHT = TileCodec.of(TileCodec.WALL, 4);
    private static final byte ICE = TileCodec.of(TileCodec.BREAKABLE, BREAKABLE_DURABILITY);
    private static final byte GOAL = TileCodec.of(TileCodec.GOAL, 0);

    private static final List<Point> CORNERS = List.of(
            new Point(0, 0), new Point(SIZE - 1, 0), new Point(0, SIZE - 1), new Point(SIZE - 1, SIZE - 1));

    /** A new fair random map, or empty if none was found in {@value #MAX_ATTEMPTS} tries. */
    public Optional<GameMap> generate() {
        return generate(ThreadLocalRandom.current().nextLong());
    }

    /** Same as {@link #generate()}, but the same seed always gives the same map. */
    public Optional<GameMap> generate(long seed) {
        long startedAt = System.nanoTime();
        Random random = new Random(seed);
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            Optional<GameMap> map = build(random);
            if (map.isPresent()) {
                log.info("Random map from seed {} after {} tries in {} ms", seed, attempt, elapsedMs(startedAt));
                return map;
            }
        }
        log.warn("No fair random map from seed {} in {} tries ({} ms)", seed, MAX_ATTEMPTS, elapsedMs(startedAt));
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

        int obstacles = between(random, MIN_OBSTACLES, MAX_OBSTACLES);
        int placed = 0;
        // Plenty of tries; a crowded map just ends up with a few obstacles less.
        for (int tries = 0; placed < obstacles && tries < obstacles * 20; tries++) {
            boolean center = random.nextInt(100) < CENTER_PERCENT;
            int x = center ? between(random, CENTER_AREA_MIN, CENTER_AREA_MAX) : random.nextInt(SIZE);
            int y = center ? between(random, CENTER_AREA_MIN, CENTER_AREA_MAX) : random.nextInt(SIZE);
            if (!isFree(tiles, x, y)) {
                continue;
            }
            int roll = random.nextInt(100);
            if (roll < 15) {
                // Big bush: two cells wide, needs the cell on its right too.
                if (x + 1 < SIZE && isFree(tiles, x + 1, y)) {
                    tiles[y][x] = BIG_BUSH_LEFT;
                    tiles[y][x + 1] = BIG_BUSH_RIGHT;
                    placed += 2;
                }
                continue;
            }
            if (roll < 40) {
                tiles[y][x] = SMALL_TREE;
            } else if (roll < 55) {
                tiles[y][x] = BIG_TREE;
            } else if (roll < 75) {
                tiles[y][x] = SMALL_BUSH;
            } else {
                tiles[y][x] = ICE;
            }
            placed++;
        }

        List<Point> blocks = new ArrayList<>();
        for (int tries = 0; blocks.size() < MOVABLE_BLOCKS && tries < 200; tries++) {
            Point p = new Point(random.nextInt(SIZE), random.nextInt(SIZE));
            if (isFree(tiles, p.x(), p.y()) && !blocks.contains(p)) {
                blocks.add(p);
            }
        }

        List<Point> goals = fairGoalCells(tiles, blocks);
        if (goals.isEmpty()) {
            return Optional.empty();
        }
        Point goal = goals.get(random.nextInt(goals.size()));
        tiles[goal.y()][goal.x()] = GOAL;
        return Optional.of(new GameMap(RANDOM_ID, RANDOM_NAME, tiles, goal, CORNERS, List.copyOf(blocks)));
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

    /** True if (x, y) is empty and not a spawn corner. */
    private static boolean isFree(byte[][] tiles, int x, int y) {
        return tiles[y][x] == EMPTY && !CORNERS.contains(new Point(x, y));
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private static long elapsedMs(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }
}
