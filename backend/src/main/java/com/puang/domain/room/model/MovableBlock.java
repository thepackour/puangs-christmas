package com.puang.domain.room.model;

/** A movable block on the board. Its id is its index in {@link Board#getMovableBlocks()}. */
public record MovableBlock(int x, int y, byte colorId) {}
