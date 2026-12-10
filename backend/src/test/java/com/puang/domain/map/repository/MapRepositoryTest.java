package com.puang.domain.map.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.puang.domain.map.model.GameMap;
import org.junit.jupiter.api.Test;

class MapRepositoryTest {

    private final MapRepository repository = new MapRepository();

    @Test
    void loadsEveryMapFileSortedById() {
        assertThat(repository.findAll()).extracting(GameMap::id).containsExactly("map-01", "map-02", "map-03");
        assertThat(repository.findDefault()).get().extracting(GameMap::id).isEqualTo("map-01");
    }

    @Test
    void mapsAre16x16WithFourSpawnsAndGoalTile() {
        for (GameMap map : repository.findAll()) {
            assertThat(map.tiles().length).isEqualTo(16);
            assertThat(map.tiles()[0].length).isEqualTo(16);
            assertThat(map.spawns()).hasSize(4);
            assertThat(Byte.toUnsignedInt(map.tiles()[map.goal().y()][map.goal().x()])).isEqualTo(64);
            assertThat(map.name()).matches("[ -~]+"); // English (ASCII) names only
        }
    }

    @Test
    void copyTilesDoesNotShareRows() {
        GameMap map = repository.findDefault().orElseThrow();
        byte[][] copy = map.copyTiles();
        copy[0][0] = 99;
        assertThat(map.tiles()[0][0]).isNotEqualTo((byte) 99);
    }
}
