package com.puang.domain.map.dto;

import com.puang.domain.map.model.GameMap;
import com.puang.domain.room.dto.RoomResponse;

/**
 * A map for the map picker. {@code tiles} lets the app draw a small preview.
 *
 * @param tiles tiles[y][x] as unsigned byte values (0-255)
 */
public record MapResponse(String id, String name, int[][] tiles) {

    public static MapResponse from(GameMap map) {
        return new MapResponse(map.id(), map.name(), RoomResponse.toUnsigned(map.tiles()));
    }
}
