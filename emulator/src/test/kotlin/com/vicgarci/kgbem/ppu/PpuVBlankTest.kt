package com.vicgarci.kgbem.ppu

import kotlin.test.Test
import kotlin.test.assertEquals

class PpuVBlankTest {

    private var vBlankRequests = 0
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = { vBlankRequests++ },
        requestStatInterrupt = {},
    )

    @Test
    fun vBlank_atStartOfLine144_isRequested() {
        ppu.tick(V_BLANK_START)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun vBlank_atEndOfLine143_isNotRequested() {
        ppu.tick(V_BLANK_START - 1)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun vBlank_throughTheRestOfVBlank_isNotRequestedAgain() {
        ppu.tick(V_BLANK_START)

        ppu.tick(10 * DOTS_PER_LINE - 1)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun vBlank_overTwoFrames_isRequestedTwice() {
        ppu.tick(2 * DOTS_PER_FRAME)

        assertEquals(2, vBlankRequests)
    }
}
