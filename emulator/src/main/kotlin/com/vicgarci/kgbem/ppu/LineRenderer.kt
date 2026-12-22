package com.vicgarci.kgbem.ppu

/**
 * Draws the picture one line at a time into a framebuffer it reuses for every frame: the background,
 * the window over it, and the sprites.
 */
internal class LineRenderer(
    private val registers: LcdRegisters,
    private val videoRam: VideoRam,
    oam: Oam,
) {

    private val framebuffer = ByteArray(Frame.WIDTH * Frame.HEIGHT)
    private val spriteRenderer = SpriteRenderer(registers, videoRam, oam)

    /** The current line before the sprites, which need its colour indices, as shades can repeat. */
    private val backgroundIndices = ByteArray(Frame.WIDTH)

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
        if (registers.backgroundEnabled) drawBackgroundAndWindow(ly) else drawBlank(ly)
        spriteRenderer.drawLine(ly, backgroundIndices, framebuffer)
    }

    /** A copy of the framebuffer, which later lines do not change. */
    fun completedFrame(): Frame = Frame(framebuffer.copyOf())

    /** Shade 0 whatever BGP says, and colour index 0 to the sprites. */
    private fun drawBlank(ly: Int) {
        val lineStart = ly * Frame.WIDTH
        backgroundIndices.fill(0)
        framebuffer.fill(0, lineStart, lineStart + Frame.WIDTH)
    }

    private fun drawBackgroundAndWindow(ly: Int) {
        val lineStart = ly * Frame.WIDTH
        val windowX = if (windowYReached && registers.windowEnabled) registers.wx - WX_OFFSET else Frame.WIDTH
        val bgY = (ly + registers.scy) and 0xFF
        for (x in 0 until Frame.WIDTH) {
            val colorIndex = if (x >= windowX) {
                mapPixel(registers.windowTileMap, x - windowX, windowRow)
            } else {
                mapPixel(registers.backgroundTileMap, (x + registers.scx) and 0xFF, bgY)
            }
            backgroundIndices[x] = colorIndex.toByte()
            framebuffer[lineStart + x] = shade(registers.bgp, colorIndex)
        }
        if (windowX < Frame.WIDTH) windowRow++
    }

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
