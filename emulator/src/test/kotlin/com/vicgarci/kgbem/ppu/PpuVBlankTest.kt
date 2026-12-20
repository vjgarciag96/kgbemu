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
        ppu.tick(144 * 456)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun vBlank_atEndOfLine143_isNotRequested() {
        ppu.tick(144 * 456 - 1)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun vBlank_throughTheRestOfVBlank_isNotRequestedAgain() {
        ppu.tick(144 * 456)

        ppu.tick(10 * 456 - 1)

        assertEquals(1, vBlankRequests)
    }

    @Test
    fun vBlank_overTwoFrames_isRequestedTwice() {
        ppu.tick(2 * 70_224)

        assertEquals(2, vBlankRequests)
    }
}
