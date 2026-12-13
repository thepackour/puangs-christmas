package com.puang.domain.map.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.model.GameMap.Point;
import com.puang.global.util.TileCodec;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MapGeneratorTest {

    private static final int SEEDS = 300;

    private final MapGenerator generator = new MapGenerator();
    /** Generated once: a map takes about 20 ms, and most tests look at all of them. */
    private static List<GameMap> maps;

    @BeforeAll
    static void generateMaps() {
        MapGenerator generator = new MapGenerator();
        maps = LongStream.range(0, SEEDS).mapToObj(generator::generate).flatMap(Optional::stream).toList();
    }

    @Test
    void almostEverySeedGivesAMap() {
        // A seed only fails after MAX_ATTEMPTS bad tries in a row; the room then falls back to a premade map.
        assertThat(maps).hasSizeGreaterThanOrEqualTo(SEEDS * 99 / 100);
    }

    @Test
    void generatedMapsAreFair() {
        for (GameMap map : maps) {
            int[] moves = MapSolver.minMovesFromSpawns(map);
            assertThat(moves).as("min moves of %s", map).hasSize(4);
            for (int m : moves) {
                assertThat(m).isBetween(MapGenerator.MIN_MOVES, MapGenerator.MAX_MOVES);
            }
            int min = Arrays.stream(moves).min().orElseThrow();
            int max = Arrays.stream(moves).max().orElseThrow();
            assertThat(max - min).isLessThanOrEqualTo(MapGenerator.MAX_MOVE_GAP);
        }
    }

    @Test
    void shapeMatchesPremadeMaps() {
        for (GameMap map : maps) {
            assertThat(map.id()).isEqualTo(MapGenerator.RANDOM_ID);
            assertThat(map.name()).isEqualTo(MapGenerator.RANDOM_NAME);
            assertThat(map.tiles()).hasDimensions(16, 16);
            assertThat(map.spawns()).containsExactly(
                    new Point(0, 0), new Point(15, 0), new Point(0, 15), new Point(15, 15));
            map.spawns().forEach(s -> assertThat(map.tiles()[s.y()][s.x()]).isZero());

            Point goal = map.goal();
            assertThat(goal.x()).isBetween(MapGenerator.GOAL_MIN, MapGenerator.GOAL_MAX);
            assertThat(goal.y()).isBetween(MapGenerator.GOAL_MIN, MapGenerator.GOAL_MAX);
            assertThat(Byte.toUnsignedInt(map.tiles()[goal.y()][goal.x()])).isEqualTo(64);
            assertThat(countGoalTiles(map)).isEqualTo(1);

            assertThat(map.movableBlocks()).hasSize(MapGenerator.BLOCKS_PER_HALF * 2).doesNotHaveDuplicates();
            map.movableBlocks().forEach(b -> assertThat(map.tiles()[b.y()][b.x()]).isZero());
            assertThat(map.movableBlocks()).doesNotContainAnyElementsOf(map.spawns());
        }
    }

    @Test
    void obstaclesAndBlocksAreRotationallySymmetric() {
        for (GameMap map : maps) {
            byte[][] t = map.tiles();
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    Point m = MapGenerator.mirror(new Point(x, y));
                    if (new Point(x, y).equals(map.goal()) || m.equals(map.goal())) {
                        continue; // the goal is the one cell without a twin
                    }
                    assertThat(mirrored(t[y][x])).as("(%d,%d)", x, y).isEqualTo(t[m.y()][m.x()]);
                }
            }
            List<Point> blocks = map.movableBlocks();
            assertThat(blocks.stream().map(MapGenerator::mirror).toList()).containsExactlyInAnyOrderElementsOf(blocks);
        }
    }

    @Test
    void bigBushesAreWholeLeftRightPairs() {
        for (GameMap map : maps) {
            byte[][] t = map.tiles();
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (t[y][x] == TileCodec.of(TileCodec.WALL, 3)) {
                        assertThat(x).isLessThan(15);
                        assertThat(t[y][x + 1]).isEqualTo(TileCodec.of(TileCodec.WALL, 4));
                    }
                    if (t[y][x] == TileCodec.of(TileCodec.WALL, 4)) {
                        assertThat(x).isGreaterThan(0);
                        assertThat(t[y][x - 1]).isEqualTo(TileCodec.of(TileCodec.WALL, 3));
                    }
                }
            }
        }
    }

    @Test
    void sameSeedGivesSameMap() {
        GameMap a = generator.generate(42).orElseThrow();
        GameMap b = generator.generate(42).orElseThrow();
        assertThat(a.tiles()).isDeepEqualTo(b.tiles());
        assertThat(a.goal()).isEqualTo(b.goal());
        assertThat(a.movableBlocks()).isEqualTo(b.movableBlocks());
    }

    @Test
    void placeholderIsEmptyWithCornerSpawns() {
        GameMap p = MapGenerator.placeholder();
        assertThat(p.id()).isEqualTo(MapGenerator.RANDOM_ID);
        assertThat(p.tiles()).hasDimensions(16, 16);
        assertThat(countGoalTiles(p)).isZero();
        assertThat(p.spawns()).hasSize(4);
        assertThat(p.movableBlocks()).isEmpty();
    }

    private static int countGoalTiles(GameMap map) {
        int count = 0;
        for (byte[] row : map.tiles()) {
            for (byte tile : row) {
                if (TileCodec.isGoal(tile)) {
                    count++;
                }
            }
        }
        return count;
    }

    /** What a tile looks like on the other side: big bush halves swap, everything else stays. */
    private static byte mirrored(byte tile) {
        if (tile == TileCodec.of(TileCodec.WALL, 3)) {
            return TileCodec.of(TileCodec.WALL, 4);
        }
        if (tile == TileCodec.of(TileCodec.WALL, 4)) {
            return TileCodec.of(TileCodec.WALL, 3);
        }
        return tile;
    }
}
