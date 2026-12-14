package com.puang.domain.room.dto.event;

/** A map tile that changed, e.g. a breakable wall that was hit. {@code tile} is the new value (0-255). */
public record TileChange(int x, int y, int tile) {}
