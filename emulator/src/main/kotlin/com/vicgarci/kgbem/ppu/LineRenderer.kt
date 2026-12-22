package com.vicgarci.kgbem.ppu

/**
 * Draws the picture one line at a time into a framebuffer it reuses for every frame.
 */
internal class LineRenderer(
    private val registers: LcdRegisters,
    private val videoRam: VideoRam,
) {

    private val framebuffer = ByteArray(Frame.WIDTH * Frame.HEIGHT)

    /**
     * Draws line [ly] from the registers as they are at the start of mode 3, as hardware latches
     * the fine scroll then. Later changes within the line are not seen.
     */
    fun drawLine(ly: Int) {
        val lineStart = ly * Frame.WIDTH
        if (!registers.backgroundEnabled) {
            framebuffer.fill(0, lineStart, lineStart + Frame.WIDTH)
            return
        }
        val tileMap = registers.backgroundTileMap
        val bgY = (ly + registers.scy) and 0xFF
        for (x in 0 until Frame.WIDTH) {
            val colorIndex = mapPixel(tileMap, (x + registers.scx) and 0xFF, bgY)
            framebuffer[lineStart + x] = ((registers.bgp ushr (colorIndex * 2)) and 3).toByte()
        }
    }

    /** A copy of the framebuffer, which later lines do not change. */
    fun completedFrame(): Frame = Frame(framebuffer.copyOf())

    /** The colour index of pixel [x], [y] (0-255) of the 256 x 256 picture [tileMap] describes. */
    private fun mapPixel(tileMap: Int, x: Int, y: Int): Int {
        val tileIndex = videoRam.tileIndex(tileMap, column = x ushr 3, row = y ushr 3)
        val tile = if (registers.unsignedTileData) {
            tileIndex * VideoRam.BYTES_PER_TILE
        } else {
            SIGNED_TILE_DATA_BASE + tileIndex.toByte() * VideoRam.BYTES_PER_TILE
        }
        return videoRam.colorIndex(tile, x and 7, y and 7)
    }

    private companion object {
        /** Where signed tile index 0 is, as an offset into VRAM. */
        const val SIGNED_TILE_DATA_BASE = 0x1000
    }
}
