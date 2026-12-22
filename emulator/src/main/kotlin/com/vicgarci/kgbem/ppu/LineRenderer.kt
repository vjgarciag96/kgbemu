package com.vicgarci.kgbem.ppu

/**
 * Draws the picture one line at a time into a framebuffer it reuses for every frame: the background,
 * and the window over it.
 */
internal class LineRenderer(
    private val registers: LcdRegisters,
    private val videoRam: VideoRam,
) {

    private val framebuffer = ByteArray(Frame.WIDTH * Frame.HEIGHT)

    /** Whether WY has matched LY at the start of a line of this frame. */
    private var windowYReached = false

    /**
     * The window row to draw next. It counts the lines the window was drawn on rather than
     * following LY, so a window hidden for some lines resumes where it stopped.
     */
    private var windowRow = 0

    /**
     * Marks dot 0 of line [ly]. WY is only compared here, so writing the current line to it later
     * in that line is too late.
     */
    fun startLine(ly: Int) {
        if (ly == 0) {
            windowYReached = false
            windowRow = 0
        }
        if (ly == registers.wy) windowYReached = true
    }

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
        val windowX = if (windowYReached && registers.windowEnabled) registers.wx - WX_OFFSET else Frame.WIDTH
        val bgY = (ly + registers.scy) and 0xFF
        for (x in 0 until Frame.WIDTH) {
            val colorIndex = if (x >= windowX) {
                mapPixel(registers.windowTileMap, x - windowX, windowRow)
            } else {
                mapPixel(registers.backgroundTileMap, (x + registers.scx) and 0xFF, bgY)
            }
            framebuffer[lineStart + x] = ((registers.bgp ushr (colorIndex * 2)) and 3).toByte()
        }
        if (windowX < Frame.WIDTH) windowRow++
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
        /** WX is the screen column of the window's left edge plus 7. */
        const val WX_OFFSET = 7

        /** Where signed tile index 0 is, as an offset into VRAM. */
        const val SIGNED_TILE_DATA_BASE = 0x1000
    }
}
