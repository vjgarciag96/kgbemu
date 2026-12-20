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
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)

        ppu.write(LCDC, LCD_OFF)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun lcdOff_midFrame_statModeReadsZero() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)

        ppu.write(LCDC, LCD_OFF)

        assertEquals(0, ppu.mode())
    }

    @Test
    fun lcdOff_tickingAFrame_leavesLyAtZero() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun lcdOff_tickingAFrame_leavesModeAtZero() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(0, ppu.mode())
    }

    @Test
    fun lcdOff_tickingAFrame_requestsNoVBlank() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun lcdOff_keepsLyEqualsLycFlag() {
        ppu.write(LYC, 7)
        ppu.tick(7 * DOTS_PER_LINE)

        ppu.write(LCDC, LCD_OFF)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag after turning the LCD off on line 7 with LYC = 7")
    }

    @Test
    fun lycWrite_whileOff_doesNotRecompareFlag() {
        ppu.write(LYC, 7)
        ppu.tick(7 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)

        ppu.write(LYC, 9)

        assertTrue(ppu.lyEqualsLycFlag(), "LY=LYC flag after writing LYC = 9 with the LCD off")
    }

    @Test
    fun lcdOff_fromFrameListener_leavesLyAtZeroForTheRestOfTheTick() {
        lateinit var turnedOffByListener: Ppu
        turnedOffByListener = Ppu.postBoot(
            requestVBlankInterrupt = {},
            requestStatInterrupt = {},
            frameListener = { turnedOffByListener.write(LCDC, LCD_OFF) },
        )

        turnedOffByListener.tick(V_BLANK_START + 3 * DOTS_PER_LINE)

        assertEquals(0, turnedOffByListener.readRegister(LY))
    }

    @Test
    fun lcdOn_recomparesLyEqualsLycFlag() {
        ppu.write(LYC, 7)
        ppu.tick(7 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LYC, 9)

        ppu.write(LCDC, LCD_ON)

        assertFalse(ppu.lyEqualsLycFlag(), "LY=LYC flag after turning the LCD on at LY 0 with LYC = 9")
    }

    @Test
    fun lcdOn_restartsAtLineZero() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)

        ppu.write(LCDC, LCD_ON)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun lcdOn_restartsInOamScan() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)

        ppu.write(LCDC, LCD_ON)

        assertEquals(2, ppu.mode())
    }

    @Test
    fun lcdOn_reachesLineOneAfter456Dots() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, LCD_ON)

        ppu.tick(DOTS_PER_LINE)

        assertEquals(1, ppu.readRegister(LY))
    }

    @Test
    fun lcdOn_isStillOnLineZeroAfter455Dots() {
        ppu.tick(100 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, LCD_ON)

        ppu.tick(DOTS_PER_LINE - 1)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun powerOn_lcdIsOff() {
        val powerOn = Ppu(requestVBlankInterrupt = { vBlankRequests++ }, requestStatInterrupt = {})

        powerOn.tick(DOTS_PER_FRAME)

        assertEquals(0, vBlankRequests)
    }

    @Test
    fun powerOn_tickingDoesNotAdvanceLy() {
        val powerOn = Ppu(requestVBlankInterrupt = {}, requestStatInterrupt = {})

        powerOn.tick(5 * DOTS_PER_LINE)

        assertEquals(0, powerOn.readRegister(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOn_doesNotRestart() {
        ppu.tick(5 * DOTS_PER_LINE + DRAWING_START)

        ppu.write(LCDC, 0x93)

        assertEquals(5, ppu.readRegister(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOn_keepsDotWithinLine() {
        ppu.tick(5 * DOTS_PER_LINE + DRAWING_START)
        ppu.write(LCDC, 0x93)

        ppu.tick(DOTS_PER_LINE - DRAWING_START)

        assertEquals(6, ppu.readRegister(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOff_doesNotTurnItOn() {
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, 0x01)

        ppu.tick(DOTS_PER_LINE)

        assertEquals(0, ppu.readRegister(LY))
    }

    @Test
    fun lcdcWrite_keepingLcdOff_leavesModeZero() {
        ppu.write(LCDC, LCD_OFF)

        ppu.write(LCDC, 0x01)

        assertEquals(0, ppu.mode())
    }
}
