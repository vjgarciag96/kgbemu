package com.vicgarci.kgbem.ppu

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The STAT interrupt is requested on rising edges of the STAT line, the OR of the enabled sources:
 * mode 0 (STAT bit 3), mode 1 (bit 4), mode 2 (bit 5) and LY=LYC (bit 6).
 *
 * Tests that look at one moment tick to just before it, reset the request count, then tick into it.
 */
class PpuStatInterruptTest {

    private var statRequests = 0
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = { statRequests++ },
    )

    // One test per select bit

    @Test
    fun hBlankSelect_atStartOfHBlank_requests() {
        ppu.write(STAT, SELECT_H_BLANK)
        ppu.tick(251)
        statRequests = 0

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun hBlankSelect_beforeHBlank_doesNotRequest() {
        ppu.write(STAT, SELECT_H_BLANK)

        ppu.tick(251)

        assertEquals(0, statRequests)
    }

    @Test
    fun vBlankSelect_atStartOfLine144_requests() {
        ppu.write(STAT, SELECT_V_BLANK)
        ppu.tick(144 * 456 - 1)
        statRequests = 0

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun vBlankSelect_beforeLine144_doesNotRequest() {
        ppu.write(STAT, SELECT_V_BLANK)

        ppu.tick(144 * 456 - 1)

        assertEquals(0, statRequests)
    }

    @Test
    fun oamScanSelect_atStartOfNextLine_requests() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_OAM_SCAN)
        ppu.tick(355)

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun oamScanSelect_beforeNextLine_doesNotRequest() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_OAM_SCAN)

        ppu.tick(355)

        assertEquals(0, statRequests)
    }

    @Test
    fun lycSelect_whenLyReachesLyc_requests() {
        ppu.write(LYC, 3)
        ppu.write(STAT, SELECT_LYC)
        ppu.tick(3 * 456 - 1)

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun lycSelect_beforeLyReachesLyc_doesNotRequest() {
        ppu.write(LYC, 3)
        ppu.write(STAT, SELECT_LYC)

        ppu.tick(3 * 456 - 1)

        assertEquals(0, statRequests)
    }

    @Test
    fun oamScanSelect_atStartOfLine144_requestsThroughVBlankQuirk() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_OAM_SCAN)
        ppu.tick(144 * 456 - 101)
        statRequests = 0

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun vBlankAndOamScanSelects_atStartOfLine144_requestOnce() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_V_BLANK or SELECT_OAM_SCAN)
        ppu.tick(144 * 456 - 101)
        statRequests = 0

        ppu.tick(1)

        assertEquals(1, statRequests)
    }

    @Test
    fun oamScanSelect_throughRestOfVBlank_doesNotRequest() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_OAM_SCAN)
        ppu.tick(144 * 456 - 100)
        statRequests = 0

        ppu.tick(10 * 456 - 1)

        assertEquals(0, statRequests)
    }

    // Guards

    @Test
    fun allSelectsClear_overAWholeFrame_doNotRequest() {
        ppu.tick(70_224)

        assertEquals(0, statRequests)
    }

    @Test
    fun lycSourceStillHigh_atStartOfHBlank_blocksRequest() {
        ppu.write(LYC, 4)
        ppu.tick(4 * 456 + 100)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_LYC)
        statRequests = 0

        ppu.tick(152)

        assertEquals(0, statRequests)
    }

    @Test
    fun lycSourceLow_atStartOfHBlank_requests() {
        ppu.write(LYC, 4)
        ppu.tick(4 * 456 + 100)
        ppu.write(STAT, SELECT_H_BLANK)

        ppu.tick(152)

        assertEquals(1, statRequests)
    }

    @Test
    fun afterLineWentLow_nextHBlank_requestsAgain() {
        ppu.write(LYC, 4)
        ppu.tick(4 * 456 + 100)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_LYC)
        ppu.tick(152)
        statRequests = 0

        ppu.tick(456)

        assertEquals(1, statRequests)
    }

    @Test
    fun hBlankHandingOverToOamScan_atLineStart_doesNotRequest() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_OAM_SCAN)
        ppu.tick(355)
        statRequests = 0

        ppu.tick(1)

        assertEquals(0, statRequests)
    }

    @Test
    fun hBlankAndOamScanSelects_requestOncePerHBlankStart() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_OAM_SCAN)
        ppu.tick(356)
        statRequests = 0

        ppu.tick(3 * 456)

        assertEquals(3, statRequests)
    }

    @Test
    fun hBlankHandingOverToLyc_atLineStart_doesNotRequest() {
        ppu.write(LYC, 5)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_LYC)
        ppu.tick(5 * 456 - 1)
        statRequests = 0

        ppu.tick(1)

        assertEquals(0, statRequests)
    }

    @Test
    fun lycWrite_matchingLyWithLycSelect_requests() {
        ppu.tick(5 * 456 + 100)
        ppu.write(STAT, SELECT_LYC)

        ppu.write(LYC, 5)

        assertEquals(1, statRequests)
    }

    @Test
    fun lycWrite_matchingLyWithoutLycSelect_doesNotRequest() {
        ppu.tick(5 * 456 + 100)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_V_BLANK or SELECT_OAM_SCAN)

        ppu.write(LYC, 5)

        assertEquals(0, statRequests)
    }

    @Test
    fun statWrite_enablingActiveOamScanSource_requests() {
        ppu.tick(456 + 10)

        ppu.write(STAT, SELECT_OAM_SCAN)

        assertEquals(1, statRequests)
    }

    @Test
    fun statWrite_enablingInactiveOamScanSource_doesNotRequest() {
        ppu.tick(456 + 100)

        ppu.write(STAT, SELECT_OAM_SCAN)

        assertEquals(0, statRequests)
    }

    @Test
    fun statWrite_repeatingActiveSource_doesNotRequestAgain() {
        ppu.tick(456 + 10)
        ppu.write(STAT, SELECT_OAM_SCAN)
        statRequests = 0

        ppu.write(STAT, SELECT_OAM_SCAN)

        assertEquals(0, statRequests)
    }

    @Test
    fun statWrite_enablingVBlankAfterQuirkPulse_requests() {
        ppu.tick(100)
        ppu.write(STAT, SELECT_OAM_SCAN)
        ppu.tick(144 * 456 - 100 + 10)
        statRequests = 0

        ppu.write(STAT, SELECT_V_BLANK or SELECT_OAM_SCAN)

        assertEquals(1, statRequests)
    }

    @Test
    fun statWrite_whileLcdOff_doesNotRequest() {
        ppu.write(LCDC, LCD_OFF)

        ppu.write(STAT, SELECT_H_BLANK or SELECT_V_BLANK or SELECT_OAM_SCAN or SELECT_LYC)

        assertEquals(0, statRequests)
    }

    @Test
    fun lycWrite_whileLcdOff_doesNotRequest() {
        ppu.write(LCDC, LCD_OFF)
        ppu.write(STAT, SELECT_LYC)

        ppu.write(LYC, 1)

        assertEquals(0, statRequests)
    }

    @Test
    fun lcdOff_fromFrameListener_doesNotRequest() {
        var requests = 0
        lateinit var turnedOffByListener: Ppu
        turnedOffByListener = Ppu.postBoot(
            requestVBlankInterrupt = {},
            requestStatInterrupt = { requests++ },
            frameListener = { turnedOffByListener.write(LCDC, LCD_OFF) },
        )
        turnedOffByListener.write(LYC, 0x00)
        turnedOffByListener.tick(456)
        turnedOffByListener.write(STAT, SELECT_LYC)

        turnedOffByListener.tick(144 * 456)

        assertEquals(0, requests, "STAT requests with LYC = 0 selected, after the listener turned the LCD off at line 144")
    }

    @Test
    fun lcdOn_withLyEqualsLycAndLycSelect_requests() {
        ppu.tick(7 * 456 + 100)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(STAT, SELECT_LYC)

        ppu.write(LCDC, LCD_ON)

        assertEquals(1, statRequests)
    }

    @Test
    fun lcdOn_withoutActiveSelectedSource_doesNotRequest() {
        ppu.tick(7 * 456 + 100)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(STAT, SELECT_H_BLANK or SELECT_V_BLANK)

        ppu.write(LCDC, LCD_ON)

        assertEquals(0, statRequests)
    }

    @Test
    fun lcdOffThenOn_withActiveOamScanSource_requestsAgain() {
        ppu.tick(456 + 10)
        ppu.write(STAT, SELECT_OAM_SCAN)
        ppu.write(LCDC, LCD_OFF)
        statRequests = 0

        ppu.write(LCDC, LCD_ON)

        assertEquals(1, statRequests)
    }

    private companion object {
        const val SELECT_H_BLANK = 0x08
        const val SELECT_V_BLANK = 0x10
        const val SELECT_OAM_SCAN = 0x20
        const val SELECT_LYC = 0x40
    }
}
