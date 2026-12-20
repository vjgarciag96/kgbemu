package com.vicgarci.kgbem.ppu

import kotlin.test.Test
import kotlin.test.assertEquals

class PpuTimingTest {

    private var vBlankRequests = 0
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = { vBlankRequests++ },
        requestStatInterrupt = {},
    )

    @Test
    fun ly_after456Dots_isOne() {
        ppu.tick(DOTS_PER_LINE)

        assertEquals(1, ppu.readRegister(LY))
    }

    @Test
    fun ly_after455Dots_isStillZero() {
        ppu.tick(DOTS_PER_LINE - 1)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun ly_afterSeveralTicksAddingUpTo456Dots_isOne() {
        ppu.tick(200)
        ppu.tick(255)

        ppu.tick(1)

        assertEquals(1, ppu.readRegister(LY))
    }

    @Test
    fun mode_atDot0_isOamScan() {
        assertEquals(2, ppu.mode())
    }

    @Test
    fun mode_atDot79_isOamScan() {
        ppu.tick(DRAWING_START - 1)

        assertEquals(2, ppu.mode())
    }

    @Test
    fun mode_atDot80_isDrawing() {
        ppu.tick(DRAWING_START)

        assertEquals(3, ppu.mode())
    }

    @Test
    fun mode_atDot251_isDrawing() {
        ppu.tick(H_BLANK_START - 1)

        assertEquals(3, ppu.mode())
    }

    @Test
    fun mode_atDot252_isHBlank() {
        ppu.tick(H_BLANK_START)

        assertEquals(0, ppu.mode())
    }

    @Test
    fun mode_atDot455_isHBlank() {
        ppu.tick(DOTS_PER_LINE - 1)

        assertEquals(0, ppu.mode())
    }

    @Test
    fun mode_atStartOfNextLine_isOamScan() {
        ppu.tick(DOTS_PER_LINE)

        assertEquals(2, ppu.mode())
    }

    @Test
    fun mode_onLine143Drawing_isDrawing() {
        ppu.tick(143 * DOTS_PER_LINE + DRAWING_START)

        assertEquals(3, ppu.mode())
    }

    @Test
    fun mode_atStartOfLine144_isVBlank() {
        ppu.tick(V_BLANK_START)

        assertEquals(1, ppu.mode())
    }

    @Test
    fun mode_atEndOfLine153_isVBlank() {
        ppu.tick(DOTS_PER_FRAME - 1)

        assertEquals(1, ppu.mode())
    }

    @Test
    fun ly_atEndOfLine153_is153() {
        ppu.tick(DOTS_PER_FRAME - 1)

        assertEquals(153, ppu.readRegister(LY))
    }

    @Test
    fun ly_afterLine153_wrapsToZero() {
        ppu.tick(153 * DOTS_PER_LINE)

        ppu.tick(DOTS_PER_LINE)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun mode_afterLine153_isOamScan() {
        ppu.tick(153 * DOTS_PER_LINE)

        ppu.tick(DOTS_PER_LINE)

        assertEquals(2, ppu.mode())
    }

    @Test
    fun singleTickOfOneFrame_requestsOneVBlank() {
        ppu.tick(DOTS_PER_FRAME)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun singleTickOfOneFrame_fromMidLine_endsOnStartLine() {
        ppu.tick(5 * DOTS_PER_LINE + DRAWING_START)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(5, ppu.readRegister(LY))
    }

    @Test
    fun singleTickOfOneFrame_fromMidLine_endsInStartMode() {
        ppu.tick(5 * DOTS_PER_LINE + DRAWING_START)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(3, ppu.mode())
    }
}
