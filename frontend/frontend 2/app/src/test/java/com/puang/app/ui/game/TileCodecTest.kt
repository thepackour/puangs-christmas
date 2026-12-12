
package com.puang.app.ui.game

import org.junit.Assert.*
import org.junit.Test

class TileCodecTest {

    @Test
    fun decodeTileKinds() {
        assertEquals(
            "작은부쉬이미지",
            TileCodec.imagePlaceholder(0b00010010)
        )

        assertEquals(
            5,
            TileCodec.value(0b00100101)
        )

        assertEquals(
            TileCodec.GOAL,
            TileCodec.type(0b01000000)
        )
    }

    @Test
    fun encodeTile() {
        assertEquals(
            0b00100011,
            TileCodec.encode(TileCodec.BREAKABLE, 3)
        )
    }

    @Test
    fun decodeWallTypes() {
        assertEquals(
            "작은나무이미지",
            TileCodec.imagePlaceholder(0b00010000)
        )

        assertEquals(
            "큰나무이미지",
            TileCodec.imagePlaceholder(0b00010001)
        )

        assertEquals(
            "큰부쉬좌이미지",
            TileCodec.imagePlaceholder(0b00010011)
        )

        assertEquals(
            "큰부쉬우이미지",
            TileCodec.imagePlaceholder(0b00010100)
        )
    }
}
