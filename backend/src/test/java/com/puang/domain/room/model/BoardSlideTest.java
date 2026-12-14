package com.puang.domain.room.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.puang.global.util.TileCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BoardSlideTest {

    private Board board;

    @BeforeEach
    void setUp() {
        board = new Board(new byte[Board.SIZE][Board.SIZE]);
    }

    @Test
    void slidesToTheMapEdge() {
        SlideResult r = board.slide(3, 5, Direction.RIGHT);

        assertThat(r.endX()).isEqualTo(15);
        assertThat(r.endY()).isEqualTo(5);
        assertThat(r.path()).hasSize(12);
        assertThat(r.path().get(0)).isEqualTo(new SlideResult.Cell(4, 5));
        assertThat(r.hitWall()).isNull();
    }

    @Test
    void stopsBeforeEveryUnbreakableWallShape() {
        for (int value = 0; value <= 4; value++) {
            board.setTile(3, 10, TileCodec.of(TileCodec.WALL, value));

            SlideResult r = board.slide(3, 0, Direction.DOWN);

            assertThat(r.endY()).as("wall value %d", value).isEqualTo(9);
        }
    }

    @Test
    void stopsBeforePlayersAndMovableBlocks() {
        board.putPlayer(new RoomPlayer(2L, 0, 8));
        board.getMovableBlocks().add(new MovableBlock(8, 0, (byte) 0));

        assertThat(board.slide(0, 0, Direction.DOWN).endY()).isEqualTo(7);
        assertThat(board.slide(0, 0, Direction.RIGHT).endX()).isEqualTo(7);
    }

    @Test
    void passesOverTheGoalUnlessSomethingStopsItThere() {
        board.setTile(5, 5, TileCodec.of(TileCodec.GOAL, 0));

        assertThat(board.slide(0, 5, Direction.RIGHT).endX()).isEqualTo(15);

        board.setTile(6, 5, TileCodec.of(TileCodec.WALL, 0));
        SlideResult r = board.slide(0, 5, Direction.RIGHT);
        assertThat(r.endX()).isEqualTo(5);
        assertThat(TileCodec.isGoal(board.tileAt(r.endX(), r.endY()))).isTrue();
    }

    @Test
    void breakableWallLosesDurabilityAndBreaksAtZero() {
        board.setTile(10, 0, TileCodec.of(TileCodec.BREAKABLE, 2));

        SlideResult first = board.slide(0, 0, Direction.RIGHT);
        assertThat(first.endX()).isEqualTo(9);
        assertThat(first.hitWall()).isEqualTo(new SlideResult.TileHit(10, 0, 0b0010_0001));

        SlideResult second = board.slide(9, 0, Direction.RIGHT);
        assertThat(second.path()).isEmpty();
        assertThat(second.isNoop()).isFalse();
        assertThat(second.hitWall()).isEqualTo(new SlideResult.TileHit(10, 0, 0));
        assertThat(board.tileAt(10, 0)).isEqualTo((byte) 0);

        assertThat(board.slide(9, 0, Direction.RIGHT).endX()).isEqualTo(15);
    }

    @Test
    void blockedRightAwayIsNoop() {
        board.setTile(0, 1, TileCodec.of(TileCodec.WALL, 0));

        assertThat(board.slide(0, 0, Direction.UP).isNoop()).isTrue();
        assertThat(board.slide(0, 0, Direction.DOWN).isNoop()).isTrue();
    }
}
