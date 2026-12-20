package com.vicgarci.kgbem.ppu

/**
 * Tiles and helpers for building VRAM by hand. A tile is 8 rows of 8 colour indices, '0' to '3',
 * leftmost pixel first.
 *
 * Every row of the tiles below uses all four indices, is not a palindrome and does not repeat
 * within itself; the rows of a tile are pairwise distinct, and two tiles differ at every row. So a
 * wrong row, column, bit order, bitplane order or tile shows as a different shade.
 */
object VramFixtures {

    val TILE_A = listOf(
        "21300020",
        "01231021",
        "01200013",
        "10232320",
        "03121330",
        "20321030",
        "12113330",
        "23110111",
    )

    val TILE_B = listOf(
        "10312201",
        "32210333",
        "13102000",
        "10200131",
        "33201022",
        "31012102",
        "11311320",
        "02321232",
    )

    val TILE_C = listOf(
        "20101312",
        "13032003",
        "13132033",
        "13211000",
        "13110212",
        "12231023",
        "11300230",
        "01120030",
    )

    /** Maps colour index i to a distinct shade, not the identity, the reversal or a fixed point: 0->2, 1->3, 2->0, 3->1. */
    const val BGP_NO_FIXED_POINT = 0x4E

    /** Writes [rows] as one tile at [address]: per row, the low bitplane byte, then the high one. */
    fun Ppu.writeTile(address: Int, rows: List<String>) {
        rows.forEachIndexed { row, pixels ->
            var low = 0
            var high = 0
            pixels.forEach { pixel ->
                val colorIndex = pixel.digitToInt()
                low = (low shl 1) or (colorIndex and 1)
                high = (high shl 1) or (colorIndex shr 1)
            }
            writeVram(address + row * 2, low.toUByte())
            writeVram(address + row * 2 + 1, high.toUByte())
        }
    }

    /** Fills a tile with one colour index on every pixel. */
    fun Ppu.writeSolidTile(address: Int, colorIndex: Int) {
        writeTile(address, List(8) { colorIndex.toString().repeat(8) })
    }

    fun Ppu.writeTileMapEntry(address: Int, tileIndex: Int) {
        writeVram(address, tileIndex.toUByte())
    }

    /** The shades of [count] pixels of line [y], starting at [x]. */
    fun Frame.line(y: Int, x: Int = 0, count: Int = 8): List<Int> = List(count) { shadeAt(x + it, y) }

    /** Every shade that appears anywhere in the frame. */
    fun Frame.distinctShades(): Set<Int> {
        return (0 until Frame.HEIGHT).flatMap { y -> (0 until Frame.WIDTH).map { x -> shadeAt(x, y) } }.toSet()
    }
}
