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
        assertEquals(0x91, read(LCDC))
    }

    @Test
    fun bgp_postBoot_isFC() {
        assertEquals(0xFC, read(BGP))
    }

    @Test
    fun scrollAndLyc_postBoot_areZero() {
        assertEquals(listOf(0, 0, 0), listOf(read(SCY), read(SCX), read(LYC)))
    }

    @Test
    fun ly_postBoot_isZero() {
        assertEquals(0, read(LY))
    }

    @Test
    fun stat_postBoot_readsOamScanWithLyEqualsLyc() {
        assertEquals(0x86, read(STAT))
    }

    @Test
    fun registers_readBackDistinctWrittenValues() {
        write(SCY, 0x13)
        write(SCX, 0x27)
        write(LYC, 0x3A)
        write(BGP, 0x4E)
        write(LCDC, 0x95)
        write(OBP0, 0x61)
        write(OBP1, 0x72)
        write(WY, 0x84)
        write(WX, 0x9B)

        val values = listOf(SCY, SCX, LYC, BGP, LCDC, OBP0, OBP1, WY, WX).map { read(it) }

        assertEquals(listOf(0x13, 0x27, 0x3A, 0x4E, 0x95, 0x61, 0x72, 0x84, 0x9B), values)
    }

    @Test
    fun statWrite_keepsOnlyInterruptSelectBits() {
        ppu.tick(456 + 300) // line 1, HBlank: mode 0 and LY != LYC, so bits 0-2 read 0

        write(STAT, 0xFF)

        assertEquals(0xF8, read(STAT))
    }

    @Test
    fun statWrite_ofZero_stillReadsBit7() {
        ppu.tick(456 + 300)

        write(STAT, 0x00)

        assertEquals(0x80, read(STAT))
    }

    @Test
    fun statWrite_doesNotChangeModeOrLyEqualsLycFlag() {
        write(STAT, 0x00)

        assertEquals(0x86, read(STAT))
    }

    @Test
    fun ly_ignoresWrites() {
        ppu.tick(3 * 456)

        write(LY, 0x42)

        assertEquals(3, read(LY))
    }

    @Test
    fun lyEqualsLycFlag_whenLyReachesLyc_isSet() {
        write(LYC, 2)

        ppu.tick(2 * 456)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag on line 2 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_onLineBeforeLyc_isClear() {
        write(LYC, 2)

        ppu.tick(2 * 456 - 1)

        assertFalse(lyEqualsLycFlag(), "LY=LYC flag on line 1 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_onLineAfterLyc_isClear() {
        write(LYC, 2)
        ppu.tick(2 * 456)

        ppu.tick(456)

        assertFalse(lyEqualsLycFlag(), "LY=LYC flag on line 3 with LYC = 2")
    }

    @Test
    fun lyEqualsLycFlag_whenLyWrapsToLycZero_isSet() {
        ppu.tick(70_223)

        ppu.tick(1)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag back on line 0 with LYC = 0")
    }

    @Test
    fun lyEqualsLycFlag_inVBlankLine_isSet() {
        write(LYC, 150)

        ppu.tick(150 * 456)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag on line 150 with LYC = 150")
    }

    @Test
    fun lycWrite_matchingCurrentLy_setsFlagAtOnce() {
        ppu.tick(5 * 456)

        write(LYC, 5)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag after writing LYC = LY = 5")
    }

    @Test
    fun lycWrite_differingFromCurrentLy_clearsFlagAtOnce() {
        ppu.tick(5 * 456)
        write(LYC, 5)

        write(LYC, 6)

        assertFalse(lyEqualsLycFlag(), "LY=LYC flag after writing LYC = 6 on line 5")
    }

    private fun lyEqualsLycFlag(): Boolean = read(STAT) and 0x04 != 0

    private fun read(address: Int): Int = ppu.read(address).toInt()

    private fun write(address: Int, value: Int) = ppu.write(address, value.toUByte())

    private companion object {
        const val LCDC = 0xFF40
        const val STAT = 0xFF41
        const val SCY = 0xFF42
        const val SCX = 0xFF43
        const val LY = 0xFF44
        const val LYC = 0xFF45
        const val BGP = 0xFF47
        const val OBP0 = 0xFF48
        const val OBP1 = 0xFF49
        const val WY = 0xFF4A
        const val WX = 0xFF4B
    }
}
