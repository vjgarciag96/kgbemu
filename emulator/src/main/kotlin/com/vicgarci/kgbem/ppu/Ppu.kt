package com.vicgarci.kgbem.ppu

/**
 * The DMG PPU: LCD timing, LCDC/STAT/SCY/SCX/LY/LYC/BGP (plus OBP0/OBP1/WY/WX as plain
 * storage), VRAM, and background rendering into a framebuffer, advanced in dots (T-cycles) by
 * [tick]. Each completed frame goes to [frameListener] at the start of V-Blank.
 *
 * A new instance is in the power-on state: every register 0, so the LCD is off.
 */
class Ppu(
    private val requestVBlankInterrupt: () -> Unit,
    private val requestStatInterrupt: () -> Unit,
    private val frameListener: FrameListener? = null,
) {

    private val videoRam = ByteArray(VRAM_ADDRESSES.count())
    private val framebuffer = ByteArray(Frame.WIDTH * Frame.HEIGHT)

    private var lcdc = 0
    private var statSelects = 0
    private var scy = 0
    private var scx = 0
    private var lyc = 0
    private var bgp = 0
    private var obp0 = 0
    private var obp1 = 0
    private var wy = 0
    private var wx = 0

    private var ly = 0
    private var dot = 0
    private var mode = MODE_H_BLANK
    private var lyEqualsLyc = false

    /** The OR of the enabled STAT interrupt sources at the last evaluation. */
    private var statLine = false

    private val lcdOn: Boolean
        get() = lcdc and LCDC_LCD_ENABLE != 0

    /** Advances [tCycles] dots, applying every mode, line and frame transition crossed, in order. */
    fun tick(tCycles: Int) {
        if (!lcdOn) return
        var remaining = tCycles
        while (true) {
            val untilEvent = nextEventDot() - dot
            if (remaining < untilEvent) {
                dot += remaining
                return
            }
            remaining -= untilEvent
            dot += untilEvent
            applyEvent()
            // The frame listener may have turned the LCD off.
            if (!lcdOn) return
        }
    }

    fun read(address: Int): UByte {
        val value = when (address) {
            LCDC -> lcdc
            STAT -> STAT_UNUSED_BIT or statSelects or (if (lyEqualsLyc) STAT_LYC_FLAG else 0) or mode
            SCY -> scy
            SCX -> scx
            LY -> ly
            LYC -> lyc
            BGP -> bgp
            OBP0 -> obp0
            OBP1 -> obp1
            WY -> wy
            WX -> wx
            else -> error("Not a PPU register: $address")
        }
        return value.toUByte()
    }

    fun write(address: Int, value: UByte) {
        val byte = value.toInt()
        when (address) {
            LCDC -> writeLcdc(byte)
            STAT -> writeStat(byte)
            SCY -> scy = byte
            SCX -> scx = byte
            LY -> Unit
            LYC -> writeLyc(byte)
            BGP -> bgp = byte
            OBP0 -> obp0 = byte
            OBP1 -> obp1 = byte
            WY -> wy = byte
            WX -> wx = byte
            else -> error("Not a PPU register: $address")
        }
    }

    /** VRAM, 0x8000-0x9FFF. No access blocking in modes 2 and 3. */
    fun readVram(address: Int): UByte = videoRam[address - VRAM_START].toUByte()

    fun writeVram(address: Int, value: UByte) {
        videoRam[address - VRAM_START] = value.toByte()
    }

    private fun nextEventDot(): Int = when (mode) {
        MODE_OAM_SCAN -> DRAWING_START
        MODE_DRAWING -> H_BLANK_START
        else -> DOTS_PER_LINE
    }

    private fun applyEvent() {
        when (mode) {
            MODE_OAM_SCAN -> {
                mode = MODE_DRAWING
                renderLine()
            }
            MODE_DRAWING -> mode = MODE_H_BLANK
            else -> return startNextLine()
        }
        updateStatLine()
    }

    private fun startNextLine() {
        dot = 0
        ly++
        when {
            ly == V_BLANK_FIRST_LINE -> {
                mode = MODE_V_BLANK
                requestVBlankInterrupt()
            }
            ly == LINES_PER_FRAME -> {
                ly = 0
                mode = MODE_OAM_SCAN
            }
            ly < V_BLANK_FIRST_LINE -> mode = MODE_OAM_SCAN
        }
        compareLyc()
        // Mode and LY change at the same dot, so they are evaluated together and a source handing
        // over to another leaves no low gap.
        updateStatLine(vBlankStart = ly == V_BLANK_FIRST_LINE)
        // Last, so that a listener writing registers sees this line fully started.
        if (ly == V_BLANK_FIRST_LINE) frameListener?.onFrame(Frame(framebuffer.copyOf()))
    }

    /**
     * Draws the background of line [ly] from the registers as they are at the start of mode 3, as
     * hardware latches the fine scroll then. Later changes within the line are not seen.
     */
    private fun renderLine() {
        val lineStart = ly * Frame.WIDTH
        if (lcdc and LCDC_BG_ENABLE == 0) {
            framebuffer.fill(0, lineStart, lineStart + Frame.WIDTH)
            return
        }
        val bgY = (ly + scy) and 0xFF
        val tileMapRow = (if (lcdc and LCDC_BG_TILE_MAP != 0) TILE_MAP_1 else TILE_MAP_0) +
            (bgY ushr 3) * TILE_MAP_WIDTH
        val tileRowOffset = (bgY and 7) * BYTES_PER_TILE_ROW
        val unsignedTileData = lcdc and LCDC_BG_TILE_DATA != 0
        for (x in 0 until Frame.WIDTH) {
            val bgX = (x + scx) and 0xFF
            val tileIndex = videoRam[tileMapRow + (bgX ushr 3)].toInt()
            val tile = if (unsignedTileData) {
                (tileIndex and 0xFF) * BYTES_PER_TILE
            } else {
                SIGNED_TILE_DATA_BASE + tileIndex * BYTES_PER_TILE
            }
            val low = videoRam[tile + tileRowOffset].toInt()
            val high = videoRam[tile + tileRowOffset + 1].toInt()
            val bit = 7 - (bgX and 7)
            val colorIndex = (((high ushr bit) and 1) shl 1) or ((low ushr bit) and 1)
            framebuffer[lineStart + x] = ((bgp ushr (colorIndex * 2)) and 3).toByte()
        }
    }

    private fun writeLcdc(value: Int) {
        val wasOn = lcdOn
        lcdc = value
        when {
            wasOn && !lcdOn -> {
                ly = 0
                dot = 0
                mode = MODE_H_BLANK
                statLine = false
            }
            // Turning off already reset LY and the dot, so the frame restarts at line 0, dot 0.
            !wasOn && lcdOn -> {
                mode = MODE_OAM_SCAN
                compareLyc()
                updateStatLine()
            }
        }
    }

    private fun writeLyc(value: Int) {
        lyc = value
        if (lcdOn) {
            compareLyc()
            updateStatLine()
        }
    }

    private fun writeStat(value: Int) {
        statSelects = value and STAT_SELECTS
        if (lcdOn) updateStatLine()
    }

    private fun compareLyc() {
        lyEqualsLyc = ly == lyc
    }

    /**
     * Re-evaluates the STAT line and requests the STAT interrupt on its rising edge only.
     *
     * [vBlankStart] adds the DMG quirk where the mode 2 select also fires at the start of line
     * 144. It is a pulse: it can raise the interrupt but does not hold the line high.
     */
    private fun updateStatLine(vBlankStart: Boolean = false) {
        val line = (mode == MODE_H_BLANK && statSelects and STAT_SELECT_H_BLANK != 0) ||
            (mode == MODE_V_BLANK && statSelects and STAT_SELECT_V_BLANK != 0) ||
            (mode == MODE_OAM_SCAN && statSelects and STAT_SELECT_OAM_SCAN != 0) ||
            (lyEqualsLyc && statSelects and STAT_SELECT_LYC != 0)
        val vBlankPulse = vBlankStart && statSelects and STAT_SELECT_OAM_SCAN != 0
        if ((line || vBlankPulse) && !statLine) requestStatInterrupt()
        statLine = line
    }

    companion object {
        /** The LCD registers, 0xFF40-0xFF4B without DMA (0xFF46), which is not the PPU's. */
        val ADDRESSES: Set<Int> = ((0xFF40..0xFF45) + (0xFF47..0xFF4B)).toSet()
        val VRAM_ADDRESSES: IntRange = 0x8000..0x9FFF

        /** The state the DMG boot ROM leaves: LCDC 0x91, BGP 0xFC, LCD on at line 0, dot 0, mode 2. */
        fun postBoot(
            requestVBlankInterrupt: () -> Unit,
            requestStatInterrupt: () -> Unit,
            frameListener: FrameListener? = null,
        ): Ppu {
            return Ppu(requestVBlankInterrupt, requestStatInterrupt, frameListener).apply {
                write(LCDC, 0x91.toUByte())
                write(BGP, 0xFC.toUByte())
            }
        }

        private const val LCDC = 0xFF40
        private const val STAT = 0xFF41
        private const val SCY = 0xFF42
        private const val SCX = 0xFF43
        private const val LY = 0xFF44
        private const val LYC = 0xFF45
        private const val BGP = 0xFF47
        private const val OBP0 = 0xFF48
        private const val OBP1 = 0xFF49
        private const val WY = 0xFF4A
        private const val WX = 0xFF4B

        private const val VRAM_START = 0x8000

        private const val LCDC_LCD_ENABLE = 0x80
        private const val LCDC_BG_TILE_DATA = 0x10
        private const val LCDC_BG_TILE_MAP = 0x08
        private const val LCDC_BG_ENABLE = 0x01

        // Offsets into VRAM.
        private const val TILE_MAP_0 = 0x1800
        private const val TILE_MAP_1 = 0x1C00
        private const val SIGNED_TILE_DATA_BASE = 0x1000
        private const val TILE_MAP_WIDTH = 32
        private const val BYTES_PER_TILE = 16
        private const val BYTES_PER_TILE_ROW = 2

        private const val STAT_UNUSED_BIT = 0x80
        private const val STAT_SELECTS = 0x78
        private const val STAT_LYC_FLAG = 0x04
        private const val STAT_SELECT_H_BLANK = 0x08
        private const val STAT_SELECT_V_BLANK = 0x10
        private const val STAT_SELECT_OAM_SCAN = 0x20
        private const val STAT_SELECT_LYC = 0x40

        private const val MODE_H_BLANK = 0
        private const val MODE_V_BLANK = 1
        private const val MODE_OAM_SCAN = 2
        private const val MODE_DRAWING = 3

        private const val DRAWING_START = 80
        private const val H_BLANK_START = 252
        private const val DOTS_PER_LINE = 456
        private const val V_BLANK_FIRST_LINE = 144
        private const val LINES_PER_FRAME = 154
    }
}
