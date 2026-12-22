package com.vicgarci.kgbem.ppu

/**
 * The DMG PPU: LCD timing, LCDC/STAT/SCY/SCX/LY/LYC/BGP/WY/WX (plus OBP0/OBP1 as plain
 * storage), VRAM and OAM, advanced in dots (T-cycles) by [tick]. A [LineRenderer] draws each line
 * at the start of its mode 3. Each completed frame goes to [frameListener] at the start of V-Blank.
 *
 * A new instance is in the power-on state: every register 0, so the LCD is off.
 */
class Ppu(
    private val requestVBlankInterrupt: () -> Unit,
    private val requestStatInterrupt: () -> Unit,
    private val frameListener: FrameListener? = null,
) {

    private val registers = LcdRegisters()
    private val videoRam = VideoRam()
    internal val oam = Oam()
    private val lineRenderer = LineRenderer(registers, videoRam)

    private var statSelects = 0
    private var lyc = 0
    private var ly = 0
    private var dot = 0
    private var mode = MODE_H_BLANK
    private var lyEqualsLyc = false

    /** The OR of the enabled STAT interrupt sources at the last evaluation. */
    private var statLine = false

    /** Advances [tCycles] dots, applying every mode, line and frame transition crossed, in order. */
    fun tick(tCycles: Int) {
        if (!registers.lcdOn) return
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
            if (!registers.lcdOn) return
        }
    }

    fun read(address: Int): UByte {
        val value = when (address) {
            LCDC -> registers.lcdc
            STAT -> STAT_UNUSED_BIT or statSelects or (if (lyEqualsLyc) STAT_LYC_FLAG else 0) or mode
            SCY -> registers.scy
            SCX -> registers.scx
            LY -> ly
            LYC -> lyc
            BGP -> registers.bgp
            OBP0 -> registers.obp0
            OBP1 -> registers.obp1
            WY -> registers.wy
            WX -> registers.wx
            else -> error("Not a PPU register: $address")
        }
        return value.toUByte()
    }

    fun write(address: Int, value: UByte) {
        val byte = value.toInt()
        when (address) {
            LCDC -> writeLcdc(byte)
            STAT -> writeStat(byte)
            SCY -> registers.scy = byte
            SCX -> registers.scx = byte
            LY -> Unit
            LYC -> writeLyc(byte)
            BGP -> registers.bgp = byte
            OBP0 -> registers.obp0 = byte
            OBP1 -> registers.obp1 = byte
            WY -> registers.wy = byte
            WX -> registers.wx = byte
            else -> error("Not a PPU register: $address")
        }
    }

    /** VRAM, 0x8000-0x9FFF. No access blocking in modes 2 and 3. */
    fun readVram(address: Int): UByte = videoRam.read(address)

    fun writeVram(address: Int, value: UByte) = videoRam.write(address, value)

    private fun nextEventDot(): Int = when (mode) {
        MODE_OAM_SCAN -> DRAWING_START
        MODE_DRAWING -> H_BLANK_START
        else -> DOTS_PER_LINE
    }

    private fun applyEvent() {
        when (mode) {
            MODE_OAM_SCAN -> {
                mode = MODE_DRAWING
                lineRenderer.drawLine(ly)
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
        lineRenderer.startLine(ly)
        compareLyc()
        // Mode and LY change at the same dot, so they are evaluated together and a source handing
        // over to another leaves no low gap.
        updateStatLine(vBlankStart = ly == V_BLANK_FIRST_LINE)
        // Last, so that a listener writing registers sees this line fully started.
        if (ly == V_BLANK_FIRST_LINE) frameListener?.onFrame(lineRenderer.completedFrame())
    }

    private fun writeLcdc(value: Int) {
        val wasOn = registers.lcdOn
        registers.lcdc = value
        when {
            wasOn && !registers.lcdOn -> {
                ly = 0
                dot = 0
                mode = MODE_H_BLANK
                statLine = false
            }
            // Turning off already reset LY and the dot, so the frame restarts at line 0, dot 0.
            !wasOn && registers.lcdOn -> {
                mode = MODE_OAM_SCAN
                lineRenderer.startLine(ly)
                compareLyc()
                updateStatLine()
            }
        }
    }

    private fun writeLyc(value: Int) {
        lyc = value
        if (registers.lcdOn) {
            compareLyc()
            updateStatLine()
        }
    }

    private fun writeStat(value: Int) {
        statSelects = value and STAT_SELECTS
        if (registers.lcdOn) updateStatLine()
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
        val VRAM_ADDRESSES: IntRange = VideoRam.ADDRESSES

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
