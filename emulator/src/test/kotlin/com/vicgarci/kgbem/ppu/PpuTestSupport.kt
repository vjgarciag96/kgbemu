package com.vicgarci.kgbem.ppu

// Register addresses and values, and helpers for reading the PPU and its frames in tests.

internal const val LCDC = 0xFF40
internal const val STAT = 0xFF41
internal const val SCY = 0xFF42
internal const val SCX = 0xFF43
internal const val LY = 0xFF44
internal const val LYC = 0xFF45
internal const val BGP = 0xFF47
internal const val OBP0 = 0xFF48
internal const val OBP1 = 0xFF49
internal const val WY = 0xFF4A
internal const val WX = 0xFF4B

/** LCDC with the LCD off and everything else as after boot. */
internal const val LCD_OFF = 0x11

/** LCDC as after boot: LCD on, tile data at 0x8000, background on. */
internal const val LCD_ON = 0x91

/** [LCD_ON] with 8x8 sprites on. */
internal const val SPRITES_ON = 0x93

// Dot timing. A line has OAM scan from dot 0, drawing (mode 3) from DRAWING_START and HBlank from
// H_BLANK_START. Lines 144-153 are V-Blank.
internal const val DOTS_PER_LINE = 456
internal const val DRAWING_START = 80
internal const val H_BLANK_START = 252
internal const val DOTS_PER_FRAME = 154 * DOTS_PER_LINE

/** The dots from the start of a frame to the start of V-Blank, at line 144. */
internal const val V_BLANK_START = 144 * DOTS_PER_LINE

internal fun Ppu.write(address: Int, value: Int) = write(address, value.toUByte())

internal fun Ppu.readRegister(address: Int): Int = read(address).toInt()

/** The mode in STAT bits 0-1. */
internal fun Ppu.mode(): Int = readRegister(STAT) and 0x03

/** The LY=LYC flag, STAT bit 2. */
internal fun Ppu.lyEqualsLycFlag(): Boolean = readRegister(STAT) and 0x04 != 0

/**
 * Ticks one whole frame, passing the start of line 144 once from anywhere before it, and returns
 * the frame delivered there, which must be the only one in [frames], filled by the PPU's listener.
 */
internal fun Ppu.renderFrame(frames: List<Frame>): Frame {
    tick(DOTS_PER_FRAME)
    return frames.single()
}

/** The shades of [count] pixels of line [y], starting at [x]. */
internal fun Frame.line(y: Int, x: Int = 0, count: Int = 8): List<Int> = List(count) { shadeAt(x + it, y) }

/** Every shade that appears anywhere in the frame. */
internal fun Frame.distinctShades(): Set<Int> {
    return (0 until Frame.HEIGHT).flatMap { y -> (0 until Frame.WIDTH).map { x -> shadeAt(x, y) } }.toSet()
}
