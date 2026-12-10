package com.puang.global.util;

/**
 * Reads the one-byte tile values of the 16x16 map.
 * Upper 4 bits = tile type, lower 4 bits = value (shape, durability, ...).
 *
 * <pre>
 * 0000 0000  empty
 * 0001 xxxx  wall that never breaks (xxxx: 0000 small tree, 0001 big tree, 0010 small bush,
 *            0011 big bush left, 0100 big bush right)
 * 0010 xxxx  breakable wall (xxxx: durability)
 * 0011 xxxx  movable block (not used in the map yet)
 * 0100 xxxx  goal
 * </pre>
 */
public final class TileCodec {

    public static final int EMPTY = 0b0000;
    public static final int WALL = 0b0001;
    public static final int BREAKABLE = 0b0010;
    public static final int MOVABLE = 0b0011;
    public static final int GOAL = 0b0100;

    private TileCodec() {}

    /** Upper 4 bits. */
    public static int typeOf(byte tile) {
        return (tile >> 4) & 0x0F;
    }

    /** Lower 4 bits. */
    public static int valueOf(byte tile) {
        return tile & 0x0F;
    }

    public static byte of(int type, int value) {
        return (byte) (((type & 0x0F) << 4) | (value & 0x0F));
    }

    public static boolean isEmpty(byte tile) {
        return typeOf(tile) == EMPTY;
    }

    public static boolean isWall(byte tile) {
        return typeOf(tile) == WALL;
    }

    public static boolean isBreakable(byte tile) {
        return typeOf(tile) == BREAKABLE;
    }

    public static boolean isGoal(byte tile) {
        return typeOf(tile) == GOAL;
    }
}
