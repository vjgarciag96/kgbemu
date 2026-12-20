package com.vicgarci.kgbem.ppu

import com.vicgarci.kgbem.ppu.VramFixtures.BGP_NO_FIXED_POINT
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_A
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_B
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_C
import com.vicgarci.kgbem.ppu.VramFixtures.distinctShades
import com.vicgarci.kgbem.ppu.VramFixtures.line
import com.vicgarci.kgbem.ppu.VramFixtures.writeSolidTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTileMapEntry
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Renders hand-built VRAM and reads the frame delivered at line 144. Unless a test is about BGP,
 * BGP maps colour indices 0, 1, 2, 3 to shades 2, 3, 0, 1.
 */
class PpuBackgroundTest {

    private val frames = mutableListOf<Frame>()
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = {},
        frameListener = { frames += it },
    ).apply { write(BGP, BGP_NO_FIXED_POINT.toUByte()) }

    @Test
    fun unsignedTileData_readsTilesFrom8000() {
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8810, TILE_B)
        ppu.writeTile(0x9010, TILE_C)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9801, 0x81)

        val frame = renderFrame()

        assertEquals(
            listOf(3, 2, 0, 1, 0, 1, 0, 2, 3, 2, 0, 2, 2, 3, 1, 3),
            frame.line(y = 3, count = 16),
            "line 3: row 3 of the tile at 0x8010, then of the tile at 0x8810",
        )
    }

    @Test
    fun signedTileData_readsIndex00From9000AndIndex80From8800() {
        write(LCDC, 0x81)
        ppu.writeTile(0x9000, TILE_A)
        ppu.writeTile(0x8000, TILE_B)
        ppu.writeTile(0x8800, TILE_C)
        ppu.writeTileMapEntry(0x9800, 0x00)
        ppu.writeTileMapEntry(0x9801, 0x80)

        val frame = renderFrame()

        assertEquals(
            listOf(3, 2, 0, 1, 0, 1, 0, 2, 3, 1, 0, 3, 3, 2, 2, 2),
            frame.line(y = 3, count = 16),
            "line 3: row 3 of the tile at 0x9000, then of the tile at 0x8800",
        )
    }

    @Test
    fun tileMapSelectClear_readsMapAt9800() {
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9C00, 0x02)

        val frame = renderFrame()

        assertEquals(listOf(3, 2, 0, 1, 0, 1, 0, 2), frame.line(y = 3), "row 3 of tile 0x01")
    }

    @Test
    fun tileMapSelectSet_readsMapAt9C00() {
        write(LCDC, 0x99)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9C00, 0x02)

        val frame = renderFrame()

        assertEquals(listOf(3, 2, 0, 2, 2, 3, 1, 3), frame.line(y = 3), "row 3 of tile 0x02")
    }

    @Test
    fun scx_scrollsByPixelsWithinATile() {
        write(SCX, 0x05)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9801, 0x02)

        val frame = renderFrame()

        assertEquals(
            listOf(2, 0, 2, 3, 2, 1, 3, 0),
            frame.line(y = 0),
            "line 0: pixels 5-7 of tile 0x01, then 0-4 of tile 0x02",
        )
    }

    @Test
    fun scy_scrollsByRowsWithinATile() {
        write(SCY, 0x03)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTileMapEntry(0x9800, 0x01)

        val frame = renderFrame()

        assertEquals(listOf(3, 2, 0, 1, 0, 1, 0, 2), frame.line(y = 0), "line 0: row 3 of tile 0x01")
    }

    @Test
    fun scy_scrollsIntoTheNextMapRow() {
        write(SCY, 0x03)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9820, 0x02)

        val frame = renderFrame()

        assertEquals(listOf(3, 2, 1, 3, 0, 0, 2, 3), frame.line(y = 5), "line 5: row 0 of tile 0x02")
    }

    @Test
    fun scx_wrapsPastTheRightEdgeOfTheBackground() {
        write(SCX, 0xFD)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x981F, 0x02)

        val frame = renderFrame()

        assertEquals(
            listOf(0, 2, 3, 0, 3, 1, 2, 2),
            frame.line(y = 0),
            "line 0: pixels 5-7 of map column 31 (tile 0x02), then 0-4 of column 0 (tile 0x01)",
        )
    }

    @Test
    fun scy_wrapsPastTheBottomEdgeOfTheBackground() {
        write(SCY, 0xFE)
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9BE0, 0x02)

        val frame = renderFrame()

        assertEquals(
            listOf(listOf(3, 3, 1, 3, 3, 1, 0, 2), listOf(0, 3, 1, 2, 2, 2, 0, 2)),
            listOf(frame.line(y = 0), frame.line(y = 2)),
            "line 0: row 6 of map row 31 (tile 0x02); line 2: row 0 of map row 0 (tile 0x01)",
        )
    }

    @Test
    fun bgp_mapsEachColourIndexToItsShade() {
        ppu.writeSolidTile(0x8000, 0)
        ppu.writeSolidTile(0x8010, 1)
        ppu.writeSolidTile(0x8020, 2)
        ppu.writeSolidTile(0x8030, 3)
        ppu.writeTileMapEntry(0x9801, 0x01)
        ppu.writeTileMapEntry(0x9802, 0x02)
        ppu.writeTileMapEntry(0x9803, 0x03)

        val frame = renderFrame()

        assertEquals(
            listOf(2, 3, 0, 1),
            listOf(frame.shadeAt(0, 0), frame.shadeAt(8, 0), frame.shadeAt(16, 0), frame.shadeAt(24, 0)),
            "colour indices 0-3 with BGP 0x4E",
        )
    }

    @Test
    fun bgp_withAnotherPalette_mapsEachColourIndexToItsShade() {
        write(BGP, 0x1B)
        ppu.writeSolidTile(0x8000, 0)
        ppu.writeSolidTile(0x8010, 1)
        ppu.writeSolidTile(0x8020, 2)
        ppu.writeSolidTile(0x8030, 3)
        ppu.writeTileMapEntry(0x9801, 0x01)
        ppu.writeTileMapEntry(0x9802, 0x02)
        ppu.writeTileMapEntry(0x9803, 0x03)

        val frame = renderFrame()

        assertEquals(
            listOf(3, 2, 1, 0),
            listOf(frame.shadeAt(0, 0), frame.shadeAt(8, 0), frame.shadeAt(16, 0), frame.shadeAt(24, 0)),
            "colour indices 0-3 with BGP 0x1B",
        )
    }

    @Test
    fun bgDisabled_drawsShadeZeroEverywhere() {
        write(LCDC, 0x90)
        ppu.writeTile(0x8000, TILE_A)

        val frame = renderFrame()

        assertEquals(setOf(0), frame.distinctShades(), "shades with LCDC bit 0 clear and BGP 0x4E")
    }

    @Test
    fun scxWrittenAfterModeThreeStarted_doesNotChangeThatLine() {
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9820, 0x01)
        ppu.writeTileMapEntry(0x9821, 0x02)
        ppu.tick(10 * 456 + 100)
        write(SCX, 0x03)

        val frame = renderFrame(alreadyTicked = 10 * 456 + 100)

        assertEquals(listOf(2, 3, 0, 2, 2, 2, 3, 1), frame.line(y = 10), "line 10: row 2 of tile 0x01, unscrolled")
    }

    @Test
    fun scxWrittenAfterModeThreeStarted_changesTheNextLine() {
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9820, 0x01)
        ppu.writeTileMapEntry(0x9821, 0x02)
        ppu.tick(10 * 456 + 100)
        write(SCX, 0x03)

        val frame = renderFrame(alreadyTicked = 10 * 456 + 100)

        assertEquals(
            listOf(1, 0, 1, 0, 2, 3, 2, 0),
            frame.line(y = 11),
            "line 11: pixels 3-7 of row 3 of tile 0x01, then 0-2 of tile 0x02",
        )
    }

    @Test
    fun scxWrittenDuringModeTwo_changesThatLine() {
        ppu.writeTile(0x8010, TILE_A)
        ppu.writeTile(0x8020, TILE_B)
        ppu.writeTileMapEntry(0x9820, 0x01)
        ppu.writeTileMapEntry(0x9821, 0x02)
        ppu.tick(10 * 456 + 50)
        write(SCX, 0x03)

        val frame = renderFrame(alreadyTicked = 10 * 456 + 50)

        assertEquals(
            listOf(2, 2, 2, 3, 1, 3, 1, 3),
            frame.line(y = 10),
            "line 10: pixels 3-7 of row 2 of tile 0x01, then 0-2 of tile 0x02",
        )
    }

    /** Ticks from post-boot (less [alreadyTicked]) to the start of line 144 and returns the frame delivered there. */
    private fun renderFrame(alreadyTicked: Int = 0): Frame {
        ppu.tick(144 * 456 - alreadyTicked)
        return frames.single()
    }

    private fun write(address: Int, value: Int) = ppu.write(address, value.toUByte())

    private companion object {
        const val LCDC = 0xFF40
        const val SCY = 0xFF42
        const val SCX = 0xFF43
        const val BGP = 0xFF47
    }
}
