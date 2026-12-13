package com.puang.domain.map.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.model.GameMap.Point;
import com.puang.domain.map.repository.MapRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class MapSolverTest {

    @Test
    void premadeMapsMatchTheMinMovesInTheReadme() {
        MapRepository maps = new MapRepository();
        assertThat(MapSolver.minMovesFromSpawns(maps.findById("map-01").orElseThrow())).containsExactly(5, 5, 6, 6);
    }

    @Test
    void stopsOnlyWhereSomethingStopsTheSlide() {
        // Goal at (3,0) on an empty row: sliding right from (0,0) passes it and stops at the edge.
        byte[][] tiles = new byte[16][16];
        tiles[0][3] = 64;
        GameMap open = map(tiles, List.of());
        assertThat(MapSolver.minMoves(open, new Point(0, 0))).isEqualTo(MapSolver.UNREACHABLE);

        // A movable block on (4,0) stops the slide right on the goal.
        GameMap withBlock = map(tiles, List.of(new Point(4, 0)));
        assertThat(MapSolver.minMoves(withBlock, new Point(0, 0))).isEqualTo(1);
    }

    @Test
    void breakableWallsCountAsWalls() {
        byte[][] tiles = new byte[16][16];
        tiles[0][3] = 64;
        tiles[0][4] = 0x22; // ice, durability 2
        assertThat(MapSolver.minMoves(map(tiles, List.of()), new Point(0, 0))).isEqualTo(1);
    }

    private static GameMap map(byte[][] tiles, List<Point> blocks) {
        return new GameMap("test", "Test", tiles, new Point(3, 0), List.of(new Point(0, 0)), blocks);
    }
}
