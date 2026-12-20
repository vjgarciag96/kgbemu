package com.vicgarci.kgbem.ppu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PpuRegistersTest {

    private val ppu = Ppu.postBoot(requestVBlankInterrupt = {}, requestStatInterrupt = {})

    @Test
    fun addresses_skipDmaBetweenLycAndBgp() {
        val served = listOf(0xFF45, 0xFF46, 0xFF47).map { it in Ppu.ADDRESSES }

        assertEquals(listOf(true, false, true), served, "whether LYC, DMA and BGP are PPU addresses")
    }

    @Test
    fun lcdc_postBoot_is91() {
        assertEquals(0x91, ppu.readRegister(LCDC))
    }

    @Test
    fun bgp_postBoot_isFC() {
        assertEquals(0xFC, ppu.readRegister(BGP))
    }

    @Test
    fun scrollAndLyc_postBoot_areZero() {
        assertEquals(listOf(0, 0, 0), listOf(ppu.readRegister(SCY), ppu.readRegister(SCX), ppu.readRegister(LYC)))
    }

    @Test
    fun ly_postBoot_isZero() {
        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun stat_postBoot_readsOamScanWithLyEqualsLyc() {
        assertEquals(0x86, ppu.readRegister(STAT))
    }

    @Test
    fun registers_readBackDistinctWrittenValues() {
        ppu.write(SCY, 0x13)
        ppu.write(SCX, 0x27)
        ppu.write(LYC, 0x3A)
        ppu.write(BGP, 0x4E)
        ppu.write(LCDC, 0x95)
        ppu.write(OBP0, 0x61)
        ppu.write(OBP1, 0x72)
        ppu.write(WY, 0x84)
        ppu.write(WX, 0x9B)

        val values = listOf(SCY, SCX, LYC, BGP, LCDC, OBP0, OBP1, WY, WX).map { ppu.readRegister(it) }

        assertEquals(listOf(0x13, 0x27, 0x3A, 0x4E, 0x95, 0x61, 0x72, 0x84, 0x9B), values)
    }

    @Test
    fun statWrite_keepsOnlyInterruptSelectBits() {
        ppu.tick(DOTS_PER_LINE + H_BLANK_START) // line 1, HBlank: mode 0 and LY != LYC, so bits 0-2 read 0

        ppu.write(STAT, 0xFF)

        assertEquals(0xF8, ppu.readRegister(STAT))
    }

    @Test
    fun statWrite_ofZero_stillReadsBit7() {
        ppu.tick(DOTS_PER_LINE + H_BLANK_START)

        ppu.write(STAT, 0x00)

        assertEquals(0x80, ppu.readRegister(STAT))
    }

    @Test
    fun statWrite_doesNotChangeModeOrLyEqualsLycFlag() {
        ppu.write(STAT, 0x00)

        assertEquals(0x86, ppu.readRegister(STAT))
    }

    @Test
    fun ly_ignoresWrites() {
        ppu.tick(3 * DOTS_PER_LINE)

        ppu.write(LY, 0x42)

        assertEquals(3, ppu.readRegister(LY))
    }

    @Test
    fun lyEqualsLycFlag_whenLyReachesLyc_isSet() {
        ppu.write(LYC, 2)

        ppu.tick(2 * DOTS_PER_LINE)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag on line 2 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_onLineBeforeLyc_isClear() {
        ppu.write(LYC, 2)

        ppu.tick(2 * DOTS_PER_LINE - 1)

        assertFalse(ppu.lyEqualsLycFlag(), "LY=LYC flag on line 1 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_onLineAfterLyc_isClear() {
        ppu.write(LYC, 2)
        ppu.tick(2 * DOTS_PER_LINE)

        ppu.tick(DOTS_PER_LINE)

        assertFalse(ppu.lyEqualsLycFlag(), "LY=LYC flag on line 3 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_whenLyWrapsToLycZero_isSet() {
        ppu.tick(DOTS_PER_FRAME - 1)

        ppu.tick(1)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag back on line 0 with LYC = 0")
    }

    @Test
    fun lyEqualsLycFlag_inVBlankLine_isSet() {
        ppu.write(LYC, 150)

        ppu.tick(150 * DOTS_PER_LINE)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag on line 150 with LYC = 150")
    }

    @Test
    fun lycWrite_matchingCurrentLy_setsFlagAtOnce() {
        ppu.tick(5 * DOTS_PER_LINE)

        ppu.write(LYC, 5)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag after writing LYC = LY = 5")
    }

    @Test
    fun lycWrite_differingFromCurrentLy_clearsFlagAtOnce() {
        ppu.tick(5 * DOTS_PER_LINE)
        ppu.write(LYC, 5)

        ppu.write(LYC, 6)

        assertFalse(ppu.lyEqualsLycFlag(), "LY=LYC flag after writing LYC = 6 on line 5")
    }
}
