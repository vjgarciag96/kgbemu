package com.vicgarci.kgbem.ppu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PpuLcdOnOffTest {

    private var vBlankRequests = 0
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = { vBlankRequests++ },
        requestStatInterrupt = {},
    )

    @Test
    fun lcdOff_midFrame_lyReadsZero() {
        ppu.tick(100 * 456 + 100)

        write(LCDC, LCD_OFF)

        assertEquals(0, read(LY))
    }

    @Test
    fun lcdOff_midFrame_statModeReadsZero() {
        ppu.tick(100 * 456 + 100)

        write(LCDC, LCD_OFF)

        assertEquals(0, mode())
    }

    @Test
    fun lcdOff_tickingAFrame_leavesLyAtZero() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)

        ppu.tick(70_224)

        assertEquals(0, read(LY))
    }

    @Test
    fun lcdOff_tickingAFrame_leavesModeAtZero() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)

        ppu.tick(70_224)

        assertEquals(0, mode())
    }

    @Test
    fun lcdOff_tickingAFrame_requestsNoVBlank() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)

        ppu.tick(70_224)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun lcdOff_keepsLyEqualsLycFlag() {
        write(LYC, 7)
        ppu.tick(7 * 456)

        write(LCDC, LCD_OFF)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag after turning the LCD off on line 7 with LYC = 7")
    }

    @Test
    fun lycWrite_whileOff_doesNotRecompareFlag() {
        write(LYC, 7)
        ppu.tick(7 * 456)
        write(LCDC, LCD_OFF)

        write(LYC, 9)

        assertTrue(lyEqualsLycFlag(), "LY=LYC flag after writing LYC = 9 with the LCD off")
    }

    @Test
    fun lcdOff_fromFrameListener_leavesLyAtZeroForTheRestOfTheTick() {
        lateinit var turnedOffByListener: Ppu
        turnedOffByListener = Ppu.postBoot(
            requestVBlankInterrupt = {},
            requestStatInterrupt = {},
            frameListener = { turnedOffByListener.write(LCDC, LCD_OFF.toUByte()) },
        )

        turnedOffByListener.tick(144 * 456 + 1000)

        assertEquals(0, turnedOffByListener.read(LY).toInt())
    }

    @Test
    fun lcdOn_recomparesLyEqualsLycFlag() {
        write(LYC, 7)
        ppu.tick(7 * 456)
        write(LCDC, LCD_OFF)
        write(LYC, 9)

        write(LCDC, LCD_ON)

        assertFalse(lyEqualsLycFlag(), "LY=LYC flag after turning the LCD on at LY 0 with LYC = 9")
    }

    @Test
    fun lcdOn_restartsAtLineZero() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)

        write(LCDC, LCD_ON)

        assertEquals(0, read(LY))
    }

    @Test
    fun lcdOn_restartsInOamScan() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)

        write(LCDC, LCD_ON)

        assertEquals(2, mode())
    }

    @Test
    fun lcdOn_reachesLineOneAfter456Dots() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)
        write(LCDC, LCD_ON)

        ppu.tick(456)

        assertEquals(1, read(LY))
    }

    @Test
    fun lcdOn_isStillOnLineZeroAfter455Dots() {
        ppu.tick(100 * 456 + 100)
        write(LCDC, LCD_OFF)
        write(LCDC, LCD_ON)

        ppu.tick(455)

        assertEquals(0, read(LY))
    }

    @Test
    fun powerOn_lcdIsOff() {
        val powerOn = Ppu(requestVBlankInterrupt = { vBlankRequests++ }, requestStatInterrupt = {})

        powerOn.tick(70_224)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun powerOn_tickingDoesNotAdvanceLy() {
        val powerOn = Ppu(requestVBlankInterrupt = {}, requestStatInterrupt = {})

        powerOn.tick(5 * 456)

        assertEquals(0, powerOn.read(LY).toInt())
    }

    @Test
    fun lcdcWrite_keepingLcdOn_doesNotRestart() {
        ppu.tick(5 * 456 + 10)

        write(LCDC, 0x93)

        assertEquals(5, read(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOn_keepsDotWithinLine() {
        ppu.tick(5 * 456 + 10)
        write(LCDC, 0x93)

        ppu.tick(446)

        assertEquals(6, read(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOff_doesNotTurnItOn() {
        write(LCDC, LCD_OFF)
        write(LCDC, 0x01)

        ppu.tick(456)

        assertEquals(0, read(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOff_leavesModeZero() {
        write(LCDC, LCD_OFF)

        write(LCDC, 0x01)

        assertEquals(0, mode())
    }

    private fun lyEqualsLycFlag(): Boolean = read(STAT) and 0x04 != 0

    private fun mode(): Int = read(STAT) and 0x03

    private fun read(address: Int): Int = ppu.read(address).toInt()

    private fun write(address: Int, value: Int) = ppu.write(address, value.toUByte())

    private companion object {
        const val LCDC = 0xFF40
        const val STAT = 0xFF41
        const val LY = 0xFF44
        const val LYC = 0xFF45
        const val LCD_OFF = 0x11
        const val LCD_ON = 0x91
    }
}
