package com.vicgarci.kgbem.ppu

import com.vicgarci.kgbem.ppu.VramFixtures.BGP_NO_FIXED_POINT
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_A
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_B
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_C
import com.vicgarci.kgbem.ppu.VramFixtures.writeTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTileMapEntry
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Renders a window from the map at 0x9C00 over a background from the map at 0x9800: TILE_A in the
 * window's top left corner, TILE_B to its right, TILE_C below it. Everything else is colour 0. BGP
 * maps colour indices 0, 1, 2, 3 to shades 2, 3, 0, 1.
 *
 * The LCD starts off: a test sets WY and WX, then turns it on at line 0. After boot WY is 0, so
 * with the LCD on the window would have started at the top already.
 */
class PpuWindowTest {

    private val frames = mutableListOf<Frame>()
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = {},
        frameListener = { frames += it },
    ).apply {
        write(LCDC, LCD_OFF)
        write(BGP, BGP_NO_FIXED_POINT)
        write(WX, 7)
        writeTile(0x8010, TILE_A)
        writeTile(0x8020, TILE_B)
        writeTile(0x8030, TILE_C)
        writeTileMapEntry(0x9C00, 0x01)
        writeTileMapEntry(0x9C01, 0x02)
        writeTileMapEntry(0x9C20, 0x03)
    }

    // Position

    @Test
    fun wx7_startsAtTheLeftEdge() {
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 3, 1, 2, 2, 2, 0, 2, 3, 2, 1, 3, 0, 0, 2, 3),
            frame.line(y = 0, count = 16),
            "line 0: row 0 of window tiles 0x01 and 0x02",
        )
    }

    @Test
    fun wxAbove7_leavesTheBackgroundToItsLeft() {
        ppu.writeTileMapEntry(0x9809, 0x02)
        ppu.write(WX, 87)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 2, 1, 3, 0, 0, 2, 3, 0, 3, 1, 2, 2, 2, 0, 2),
            frame.line(y = 0, x = 72, count = 16),
            "line 0 from x = 72: row 0 of background tile 0x02, then of window tile 0x01 from x = 80",
        )
    }

    @Test
    fun wxBelow7_cutsOffTheLeftOfTheWindow() {
        ppu.write(WX, 3)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 2, 0, 2, 3, 2, 1, 3), listOf(3, 2, 0, 3, 1, 0, 0, 3)),
            listOf(frame.line(y = 0), frame.line(y = 1)),
            "lines 0 and 1: rows 0 and 1, pixels 4-7 of window tile 0x01, then 0-3 of tile 0x02",
        )
    }

    @Test
    fun wx166_drawsOnePixelAtTheRightEdge() {
        ppu.write(WX, 166)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 2, 2, 0), listOf(2, 2, 2, 3)),
            listOf(frame.line(y = 0, x = 156, count = 4), frame.line(y = 3, x = 156, count = 4)),
            "lines 0 and 3 from x = 156: background, then pixel 0 of window tile 0x01's row at x = 159",
        )
    }

    @Test
    fun wx167_isNotDrawn() {
        ppu.write(WX, 167)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(setOf(2), frame.distinctShades(), "only the background's colour 0")
    }

    @Test
    fun scxAndScy_doNotMoveTheWindow() {
        ppu.write(SCX, 3)
        ppu.write(SCY, 5)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 0), "line 0: row 0 of window tile 0x01")
    }

    // Tiles

    @Test
    fun windowTileMapSelectClear_readsMapAt9800() {
        ppu.writeTileMapEntry(0x9800, 0x02)
        ppu.write(LCDC, 0xB9)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 2, 1, 3, 0, 0, 2, 3),
            frame.line(y = 0),
            "row 0 of tile 0x02, with the background on the map at 0x9C00",
        )
    }

    @Test
    fun windowTileMapSelectSet_readsMapAt9C00() {
        ppu.writeTileMapEntry(0x9800, 0x02)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 3, 1, 2, 2, 2, 0, 2),
            frame.line(y = 0),
            "row 0 of tile 0x01, with the background on the map at 0x9800",
        )
    }

    @Test
    fun signedTileData_readsWindowTilesAround9000() {
        ppu.writeTile(0x9010, TILE_B)
        ppu.writeTile(0x8800, TILE_C)
        ppu.writeTileMapEntry(0x9C01, 0x80)
        ppu.write(LCDC, 0xE1)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 2, 1, 3, 0, 0, 2, 3, 0, 2, 3, 2, 3, 1, 3, 0),
            frame.line(y = 0, count = 16),
            "line 0: row 0 of the tile at 0x9010, then of the tile at 0x8800",
        )
    }

    // Y condition

    @Test
    fun window_startsAtLineWy() {
        ppu.write(WY, 20)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 2, 2, 2, 2, 2, 2, 2), listOf(0, 3, 1, 2, 2, 2, 0, 2), listOf(2, 3, 0, 1, 3, 2, 0, 3)),
            listOf(frame.line(y = 19), frame.line(y = 20), frame.line(y = 21)),
            "line 19: background; lines 20 and 21: rows 0 and 1 of window tile 0x01",
        )
    }

    @Test
    fun wyChangedLaterInTheFrame_leavesTheWindowAsItWas() {
        ppu.writeTileMapEntry(0x9D40, 0x03)
        ppu.write(WY, 20)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(21 * DOTS_PER_LINE)
        ppu.write(WY, 100)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 3, 0, 2, 2, 2, 3, 1), listOf(0, 2, 3, 2, 3, 1, 3, 0)),
            listOf(frame.line(y = 22), frame.line(y = 100)),
            "line 22: row 2 of window tile 0x01; line 100, the new WY: window row 80, row 0 of tile 0x03",
        )
    }

    @Test
    fun wySetToALineAlreadyPassed_doesNotStartTheWindow() {
        ppu.write(WY, 100)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(30 * DOTS_PER_LINE)
        ppu.write(WY, 20)

        val frame = ppu.renderFrame(frames)

        assertEquals(setOf(2), frame.distinctShades(), "only the background's colour 0")
    }

    @Test
    fun wySetToTheCurrentLineDuringModeTwo_isTooLate() {
        ppu.write(WY, 100)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(30 * DOTS_PER_LINE)
        ppu.write(WY, 30)

        val frame = ppu.renderFrame(frames)

        assertEquals(setOf(2), frame.distinctShades(), "only the background's colour 0")
    }

    @Test
    fun wySetToTheNextLine_startsTheWindowThere() {
        ppu.write(WY, 100)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(30 * DOTS_PER_LINE - 1)
        ppu.write(WY, 30)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 30), "line 30: row 0 of window tile 0x01")
    }

    @Test
    fun wyReachedWhileTheWindowIsOff_countsOnceItIsTurnedOn() {
        ppu.write(WY, 10)
        ppu.write(LCDC, LCD_ON)
        ppu.tick(12 * DOTS_PER_LINE)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 12), "line 12: row 0 of window tile 0x01")
    }

    @Test
    fun wyReachedWhileTheBackgroundIsOff_countsOnceItIsTurnedOn() {
        ppu.write(WY, 10)
        ppu.write(LCDC, WINDOW_ON_BACKGROUND_OFF)
        ppu.tick(12 * DOTS_PER_LINE)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 12), "line 12: row 0 of window tile 0x01")
    }

    // Line counter

    @Test
    fun ninthWindowLine_readsTheSecondMapRow() {
        ppu.write(WY, 10)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(0, 1, 3, 3, 2, 3, 3, 3), listOf(0, 2, 3, 2, 3, 1, 3, 0)),
            listOf(frame.line(y = 17), frame.line(y = 18)),
            "line 17: row 7 of window tile 0x01; line 18: row 0 of tile 0x03 below it",
        )
    }

    // The hidden windows below start at line 10, are hidden on lines 13-17 and resume at line 18.
    // There the next row is row 3 of tile 0x01, LY - WY is row 0 of tile 0x03, and a restarted
    // counter is row 0 of tile 0x01.

    @Test
    fun hiddenByLcdcForSomeLines_resumesAtTheNextRow() {
        ppu.write(WY, 10)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(13 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_ON)
        ppu.tick(5 * DOTS_PER_LINE)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 3, 0, 2, 2, 2, 3, 1), listOf(2, 2, 2, 2, 2, 2, 2, 2), listOf(3, 2, 0, 1, 0, 1, 0, 2)),
            listOf(frame.line(y = 12), frame.line(y = 13), frame.line(y = 18)),
            "line 12: row 2 of window tile 0x01; line 13: background; line 18: row 3 of tile 0x01",
        )
    }

    @Test
    fun hiddenByWxForSomeLines_resumesAtTheNextRow() {
        ppu.write(WY, 10)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(13 * DOTS_PER_LINE)
        ppu.write(WX, 167)
        ppu.tick(5 * DOTS_PER_LINE)
        ppu.write(WX, 7)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 3, 0, 2, 2, 2, 3, 1), listOf(2, 2, 2, 2, 2, 2, 2, 2), listOf(3, 2, 0, 1, 0, 1, 0, 2)),
            listOf(frame.line(y = 12), frame.line(y = 13), frame.line(y = 18)),
            "line 12: row 2 of window tile 0x01; line 13: background; line 18: row 3 of tile 0x01",
        )
    }

    @Test
    fun hiddenByBackgroundDisableForSomeLines_resumesAtTheNextRow() {
        ppu.write(WY, 10)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(13 * DOTS_PER_LINE)
        ppu.write(LCDC, WINDOW_ON_BACKGROUND_OFF)
        ppu.tick(5 * DOTS_PER_LINE)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 3, 0, 2, 2, 2, 3, 1), listOf(0, 0, 0, 0, 0, 0, 0, 0), listOf(3, 2, 0, 1, 0, 1, 0, 2)),
            listOf(frame.line(y = 12), frame.line(y = 13), frame.line(y = 18)),
            "line 12: row 2 of window tile 0x01; line 13: blank; line 18: row 3 of tile 0x01",
        )
    }

    // A new frame

    @Test
    fun nextFrame_startsAtTheFirstRowAgain() {
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(DOTS_PER_FRAME)
        frames.clear()

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 0), "line 0: row 0 of window tile 0x01")
    }

    @Test
    fun nextFrame_needsWyToMatchAgain() {
        ppu.write(WY, 20)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(DOTS_PER_FRAME)
        val firstFrame = frames.removeFirst()
        ppu.write(WY, 200)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(setOf(0, 1, 2, 3), setOf(2)),
            listOf(firstFrame.distinctShades(), frame.distinctShades()),
            "the first frame has a window; the second only the background's colour 0",
        )
    }

    @Test
    fun lcdOffAndOn_startsAtTheFirstRowAgain() {
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(10 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 1, 2, 2, 2, 0, 2), frame.line(y = 0), "line 0: row 0 of window tile 0x01")
    }

    @Test
    fun lcdOffAndOn_needsWyToMatchAgain() {
        ppu.write(WY, 5)
        ppu.write(LCDC, WINDOW_ON)
        ppu.tick(10 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(WY, 50)
        ppu.write(LCDC, WINDOW_ON)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(2, 2, 2, 2, 2, 2, 2, 2), listOf(0, 3, 1, 2, 2, 2, 0, 2)),
            listOf(frame.line(y = 0), frame.line(y = 50)),
            "line 0: background; line 50: row 0 of window tile 0x01",
        )
    }

    private companion object {
        /** LCDC with the LCD, background and window on, tile data at 0x8000 and the window map at 0x9C00. */
        const val WINDOW_ON = 0xF1

        /** The same with LCDC bit 0 clear, which hides both the background and the window. */
        const val WINDOW_ON_BACKGROUND_OFF = 0xF0
    }
}
