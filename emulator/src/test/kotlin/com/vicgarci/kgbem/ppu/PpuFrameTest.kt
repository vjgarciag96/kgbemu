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
        ppu.tick(144 * 456)

        assertEquals(1, frames.size)
    }

    @Test
    fun frame_beforeLine144_isNotDelivered() {
        ppu.tick(144 * 456 - 1)

        assertEquals(0, frames.size)
    }

    @Test
    fun frames_overThreeFrames_areDeliveredOncePerFrame() {
        ppu.tick(3 * 70_224)

        assertEquals(3, frames.size)
    }

    @Test
    fun deliveredFrame_doesNotChangeWhenLaterFramesAreDrawn() {
        write(BGP, 0x4E)
        ppu.writeSolidTile(0x8000, 3)
        ppu.tick(144 * 456)
        ppu.writeSolidTile(0x8000, 1)

        ppu.tick(70_224)

        assertEquals(
            listOf(1, 3),
            listOf(frames[0].shadeAt(0, 0), frames[1].shadeAt(0, 0)),
            "pixel (0, 0) of the first frame (colour 3) and the second (colour 1) with BGP 0x4E",
        )
    }

    @Test
    fun frames_whileLcdOff_areNotDelivered() {
        write(LCDC, 0x11)

        ppu.tick(2 * 70_224)

        assertEquals(0, frames.size)
    }

    @Test
    fun frameCutShortByLcdOff_isNotDeliveredBeforeAFullFrameAfterLcdOn() {
        ppu.tick(80 * 456)
        write(LCDC, 0x11)
        write(LCDC, 0x91)

        ppu.tick(144 * 456 - 1)

        assertEquals(0, frames.size)
    }

    @Test
    fun frameAfterLcdOn_isDeliveredAtLine144() {
        ppu.tick(80 * 456)
        write(LCDC, 0x11)
        write(LCDC, 0x91)

        ppu.tick(144 * 456)

        assertEquals(1, frames.size)
    }

    @Test
    fun shadeAt_isRowMajor() {
        write(BGP, 0x4E)
        ppu.writeTile(0x8010, TILE_B)
        ppu.writeTile(0x8020, TILE_C)
        ppu.writeTileMapEntry(0x9800, 0x01)
        ppu.writeTileMapEntry(0x9813, 0x02)
        ppu.tick(144 * 456)

        val shades = listOf(frames.single().shadeAt(159, 0), frames.single().shadeAt(0, 1))

        assertEquals(listOf(0, 1), shades, "pixel (159, 0) is colour 2 of tile 0x02, (0, 1) colour 3 of tile 0x01")
    }

    private fun write(address: Int, value: Int) = ppu.write(address, value.toUByte())

    private companion object {
        const val LCDC = 0xFF40
        const val BGP = 0xFF47
    }
}
