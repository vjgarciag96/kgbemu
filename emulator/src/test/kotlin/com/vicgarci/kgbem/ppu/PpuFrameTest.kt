package com.vicgarci.kgbem.ppu

import com.vicgarci.kgbem.ppu.VramFixtures.TILE_B
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_C
import com.vicgarci.kgbem.ppu.VramFixtures.writeSolidTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTileMapEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class PpuFrameTest {

    private val frames = mutableListOf<Frame>()
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = {},
        frameListener = { frames += it },
    )

    @Test
    fun frame_atStartOfLine144_isDelivered() {
        ppu.tick(V_BLANK_START)

        assertEquals(1, frames.size)
    }

    @Test
    fun frame_beforeLine144_isNotDelivered() {
        ppu.tick(V_BLANK_START - 1)

        assertEquals(0, frames.size)
    }

    @Test
    fun frames_overThreeFrames_areDeliveredOncePerFrame() {
        ppu.tick(3 * DOTS_PER_FRAME)

        assertEquals(3, frames.size)
    }

    @Test
    fun deliveredFrame_doesNotChangeWhenLaterFramesAreDrawn() {
        ppu.write(BGP, 0x4E)
        ppu.writeSolidTile(0x8000, 3)
        ppu.tick(V_BLANK_START)
        ppu.writeSolidTile(0x8000, 1)

        ppu.tick(DOTS_PER_FRAME)

        assertEquals(
            listOf(1, 3),
            listOf(frames[0].shadeAt(0, 0), frames[1].shadeAt(0, 0)),
            "pixel (0, 0) of the first frame (colour 3) and the second (colour 1) with BGP 0x4E",
        )
    }

    @Test
    fun frames_whileLcdOff_areNotDelivered() {
        ppu.write(LCDC, LCD_OFF)

        ppu.tick(2 * DOTS_PER_FRAME)

        assertEquals(0, frames.size)
    }

    @Test
    fun frameCutShortByLcdOff_isNotDeliveredBeforeAFullFrameAfterLcdOn() {
        ppu.tick(80 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, LCD_ON)

        ppu.tick(V_BLANK_START - 1)

        assertEquals(0, frames.size)
    }

    @Test
    fun frameAfterLcdOn_isDeliveredAtLine144() {
        ppu.tick(80 * DOTS_PER_LINE)
        ppu.write(LCDC, LCD_OFF)
        ppu.write(LCDC, LCD_ON)

        ppu.tick(V_BLANK_START)

        assertEquals(1, frames.size)
    }

    @Test
    fun shadeAt_isRowMajor() {
        ppu.write(BGP, 0x4E)
        ppu.writeTile(0x8010, TILE_B)
        ppu.writeTile(0x8020, TILE_C)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9813, 0x02)
        ppu.tick(V_BLANK_START)

        val shades = listOf(frames.single().shadeAt(159, 0), frames.single().shadeAt(0, 1))

        assertEquals(listOf(0, 1), shades, "pixel (159, 0) is colour 2 of tile 0x02, (0, 1) colour 3 of tile 0x01")
    }
}
