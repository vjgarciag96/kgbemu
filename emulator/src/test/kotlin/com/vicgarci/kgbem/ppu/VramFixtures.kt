package com.vicgarci.kgbem.ppu

/**
 * Tiles, palettes and helpers for building VRAM and OAM by hand. A tile is 8 rows of 8 colour indices, '0' to '3',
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

    /** Maps 0->2, 1->0, 2->1, 3->3: indices 1-3 give other shades than in BGP_NO_FIXED_POINT and OBP1_DISTINCT. */
    const val OBP0_DISTINCT = 0xD2

    /** Maps 0->2, 1->1, 2->3, 3->0: indices 1-3 give other shades than in BGP_NO_FIXED_POINT and OBP0_DISTINCT. */
    const val OBP1_DISTINCT = 0x36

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

    /** Writes one OAM entry. [oamY] and [oamX] are the raw bytes: the screen position plus 16 and plus 8. */
    fun Ppu.writeSprite(index: Int, oamY: Int, oamX: Int, tile: Int, flags: Int = 0x00) {
        listOf(oamY, oamX, tile, flags).forEachIndexed { offset, value ->
            oam.write(0xFE00 + index * 4 + offset, value.toUByte())
        }
    }

    fun Ppu.writeTileMapEntry(address: Int, tileIndex: Int) {
        writeVram(address, tileIndex.toUByte())
    }
}
