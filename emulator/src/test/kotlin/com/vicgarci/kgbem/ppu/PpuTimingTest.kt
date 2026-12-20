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
        ppu.tick(456)

        assertEquals(1, ly())
    }

    @Test
    fun ly_after455Dots_isStillZero() {
        ppu.tick(455)

        assertEquals(0, ly())
    }

    @Test
    fun ly_afterSeveralTicksAddingUpTo456Dots_isOne() {
        ppu.tick(200)
        ppu.tick(255)

        ppu.tick(1)

        assertEquals(1, ly())
    }

    @Test
    fun mode_atDot0_isOamScan() {
        assertEquals(2, mode())
    }

    @Test
    fun mode_atDot79_isOamScan() {
        ppu.tick(79)

        assertEquals(2, mode())
    }

    @Test
    fun mode_atDot80_isDrawing() {
        ppu.tick(80)

        assertEquals(3, mode())
    }

    @Test
    fun mode_atDot251_isDrawing() {
        ppu.tick(251)

        assertEquals(3, mode())
    }

    @Test
    fun mode_atDot252_isHBlank() {
        ppu.tick(252)

        assertEquals(0, mode())
    }

    @Test
    fun mode_atDot455_isHBlank() {
        ppu.tick(455)

        assertEquals(0, mode())
    }

    @Test
    fun mode_atStartOfNextLine_isOamScan() {
        ppu.tick(456)

        assertEquals(2, mode())
    }

    @Test
    fun mode_onLine143Drawing_isDrawing() {
        ppu.tick(143 * 456 + 80)

        assertEquals(3, mode())
    }

    @Test
    fun mode_atStartOfLine144_isVBlank() {
        ppu.tick(144 * 456)

        assertEquals(1, mode())
    }

    @Test
    fun mode_atEndOfLine153_isVBlank() {
        ppu.tick(153 * 456 + 455)

        assertEquals(1, mode())
    }

    @Test
    fun ly_atEndOfLine153_is153() {
        ppu.tick(153 * 456 + 455)

        assertEquals(153, ly())
    }

    @Test
    fun ly_afterLine153_wrapsToZero() {
        ppu.tick(153 * 456)

        ppu.tick(456)

        assertEquals(0, ly())
    }

    @Test
    fun mode_afterLine153_isOamScan() {
        ppu.tick(153 * 456)

        ppu.tick(456)

        assertEquals(2, mode())
    }

    @Test
    fun singleTickOfOneFrame_requestsOneVBlank() {
        ppu.tick(70_224)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun singleTickOfOneFrame_fromMidLine_endsOnStartLine() {
        ppu.tick(5 * 456 + 100)

        ppu.tick(70_224)

        assertEquals(5, ly())
    }

    @Test
    fun singleTickOfOneFrame_fromMidLine_endsInStartMode() {
        ppu.tick(5 * 456 + 100)

        ppu.tick(70_224)

        assertEquals(3, mode())
    }

    private fun ly(): Int = ppu.read(0xFF44).toInt()

    private fun mode(): Int = ppu.read(0xFF41).toInt() and 0x03
}
