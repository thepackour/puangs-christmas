package com.puang.domain.map.repository;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.map.model.GameMap.Point;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Premade maps, read once from classpath:maps/*.json at startup and kept in memory.
 * Maps never change at runtime; rooms copy the tiles they need.
 */
@Repository
public class MapRepository {

    static final String LOCATION = "classpath*:maps/*.json";

    private final Map<String, GameMap> maps;

    public MapRepository() {
        this(LOCATION);
    }

    MapRepository(String location) {
        this.maps = Collections.unmodifiableMap(load(location));
    }

    private MapRepository(Map<String, GameMap> maps) {
        this.maps = Collections.unmodifiableMap(maps);
    }

    /** A repository with only the given maps (for tests). No maps means rooms get a blank map. */
    public static MapRepository of(GameMap... maps) {
        Map<String, GameMap> byId = new LinkedHashMap<>();
        for (GameMap m : maps) {
            byId.put(m.id(), m);
        }
        return new MapRepository(byId);
    }

    /** All maps, sorted by id. */
    public List<GameMap> findAll() {
        return List.copyOf(maps.values());
    }

    public Optional<GameMap> findById(String id) {
        return Optional.ofNullable(id).map(maps::get);
    }

    /** The map a new room starts with: the first one by id, or empty if there are no map files. */
    public Optional<GameMap> findDefault() {
        return maps.values().stream().findFirst();
    }

    private static Map<String, GameMap> load(String location) {
        JsonMapper json = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        Resource[] files;
        try {
            files = new PathMatchingResourcePatternResolver().getResources(location);
        } catch (IOException e) {
            throw new IllegalStateException("Can't list map files at " + location, e);
        }

        Map<String, GameMap> result = new LinkedHashMap<>();
        Arrays.stream(files)
                .sorted(Comparator.comparing(r -> String.valueOf(r.getFilename())))
                .forEach(file -> {
                    try (InputStream in = file.getInputStream()) {
                        GameMap map = toGameMap(json.readValue(in, MapFile.class));
                        result.put(map.id(), map);
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException("Can't read map file " + file.getFilename(), e);
                    }
                });
        return result;
    }

    private static GameMap toGameMap(MapFile f) {
        byte[][] tiles = new byte[f.tiles().length][];
        for (int y = 0; y < f.tiles().length; y++) {
            tiles[y] = new byte[f.tiles()[y].length];
            for (int x = 0; x < f.tiles()[y].length; x++) {
                tiles[y][x] = (byte) f.tiles()[y][x];
            }
        }
        // Spawns are listed by player number 1-4; slot = player - 1.
        List<Point> spawns = f.spawns().stream()
                .sorted(Comparator.comparingInt(Spawn::player))
                .map(s -> new Point(s.x(), s.y()))
                .toList();
        return new GameMap(f.id(), f.name(), tiles, f.goal(), spawns,
                f.movableBlocks() != null ? f.movableBlocks() : List.of());
    }

    /** Shape of a map JSON file. */
    record MapFile(String id, String name, int width, int height, Point goal,
                   List<Spawn> spawns, List<Point> movableBlocks, int[][] tiles) {}

    record Spawn(int player, int x, int y) {}
}
