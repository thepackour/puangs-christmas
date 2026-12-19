
package com.puang.app.ui.game

object TileCodec {

    const val EMPTY = 0
    const val WALL = 1
    const val BREAKABLE = 2
    const val MOVABLE = 3
    const val GOAL = 4

    fun type(tile: Int): Int =
        ((tile and 0xFF) ushr 4) and 0xF

    fun value(tile: Int): Int =
        tile and 0xF

    fun encode(
        type: Int,
        value: Int = 0
    ): Int =
        ((type and 0xF) shl 4) or (value and 0xF)


    fun imagePlaceholder(tile: Int): String =
        when (type(tile)) {

            EMPTY -> "빈타일이미지"

            WALL -> when (value(tile)) {
                0 -> "작은나무이미지"
                1 -> "큰나무이미지"
                2 -> "작은부쉬이미지"
                3 -> "큰부쉬좌이미지"
                4 -> "큰부쉬우이미지"
                else -> "벽이미지"
            }

            BREAKABLE -> "부서지는벽이미지"

            MOVABLE -> "색블럭이미지"

            GOAL -> "골타일이미지"

            else -> "알수없는타일이미지"
        }
}

enum class Direction(
    val dx: Int,
    val dy: Int
) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0)
}
