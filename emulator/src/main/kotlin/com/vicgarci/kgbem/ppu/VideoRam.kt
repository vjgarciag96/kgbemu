package com.vicgarci.kgbem.ppu

/**
 * VRAM, 0x8000-0x9FFF, and the format of the tiles and tile maps in it. [read] and [write] take
 * CPU addresses; the renderers' lookups take offsets into VRAM.
 */
internal class VideoRam {

    private val bytes = ByteArray(ADDRESSES.count())

    fun read(address: Int): UByte = bytes[address - ADDRESSES.first].toUByte()

    fun write(address: Int, value: UByte) {
        bytes[address - ADDRESSES.first] = value.toByte()
    }

    /** The tile index (0-255) at [column], [row] (0-31) of the map at [tileMap]. */
    fun tileIndex(tileMap: Int, column: Int, row: Int): Int {
        return bytes[tileMap + row * TILE_MAP_WIDTH + column].toInt() and 0xFF
    }

    /**
     * The colour index (0-3) of pixel [x], [y] of the tile at [tile]. A [y] of 8-15 is in the tile
     * after it, as in an 8x16 sprite.
     */
    fun colorIndex(tile: Int, x: Int, y: Int): Int {
        val low = bytes[tile + y * BYTES_PER_TILE_ROW].toInt()
        val high = bytes[tile + y * BYTES_PER_TILE_ROW + 1].toInt()
        val bit = 7 - x
        return (((high ushr bit) and 1) shl 1) or ((low ushr bit) and 1)
    }

    companion object {
        val ADDRESSES: IntRange = 0x8000..0x9FFF

        const val BYTES_PER_TILE = 16

        // Offsets into VRAM.
        const val TILE_MAP_0 = 0x1800
        const val TILE_MAP_1 = 0x1C00

        private const val TILE_MAP_WIDTH = 32
        private const val BYTES_PER_TILE_ROW = 2
    }
}
