package com.vicgarci.kgbem.ppu

import com.vicgarci.kgbem.ppu.VramFixtures.BGP_NO_FIXED_POINT
import com.vicgarci.kgbem.ppu.VramFixtures.OBP0_DISTINCT
import com.vicgarci.kgbem.ppu.VramFixtures.OBP1_DISTINCT
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_A
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_B
import com.vicgarci.kgbem.ppu.VramFixtures.TILE_C
import com.vicgarci.kgbem.ppu.VramFixtures.writeSolidTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeSprite
import com.vicgarci.kgbem.ppu.VramFixtures.writeTile
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Draws single sprites over a background of colour 1, shade 3. Tile 0x01 is TILE_A; tiles 0x02 and
 * 0x03 are TILE_B and TILE_C, the two halves of an 8x16 sprite.
 *
 * OBP0 maps colour indices 1, 2, 3 to shades 0, 1, 3. Both palettes map index 0 to shade 2, which
 * nothing else gives, so an index 0 drawn instead of left transparent shows as a 2.
 */
class PpuSpriteTest {

    private val frames = mutableListOf<Frame>()
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = {},
        frameListener = { frames += it },
    ).apply {
        write(LCDC, SPRITES_ON)
        write(BGP, BGP_NO_FIXED_POINT)
        write(OBP0, OBP0_DISTINCT)
        write(OBP1, OBP1_DISTINCT)
        writeSolidTile(0x8000, 1)
        writeTile(0x8010, TILE_A)
        writeTile(0x8020, TILE_B)
        writeTile(0x8030, TILE_C)
    }

    // Placement

    @Test
    fun sprite_isDrawnFromItsXMinus8() {
        ppu.writeSprite(0, oamY = 16, oamX = 48, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 1, 0, 3, 3, 3, 3, 1, 3, 3),
            frame.line(y = 0, x = 39, count = 10),
            "line 0 from x = 39: background, row 0 of tile 0x01 from x = 40, background",
        )
    }

    @Test
    fun sprite_isDrawnFromItsYMinus16() {
        ppu.writeSprite(0, oamY = 66, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(
                listOf(3, 3, 3, 3, 3, 3, 3, 3),
                listOf(1, 0, 3, 3, 3, 3, 1, 3),
                listOf(1, 3, 0, 0, 3, 0, 0, 0),
                listOf(3, 3, 3, 3, 3, 3, 3, 3),
            ),
            listOf(frame.line(y = 49), frame.line(y = 50), frame.line(y = 57), frame.line(y = 58)),
            "line 49: background; lines 50 and 57: rows 0 and 7 of tile 0x01; line 58: background",
        )
    }

    @Test
    fun spritePartlyAboveTheScreen_showsItsLowerRows() {
        ppu.writeSprite(0, oamY = 14, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(3, 0, 1, 3, 3, 3, 0, 3), frame.line(y = 0), "line 0: row 2 of tile 0x01")
    }

    @Test
    fun spritePartlyBelowTheScreen_showsItsUpperRows() {
        ppu.writeSprite(0, oamY = 158, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(3, 0, 1, 3, 0, 3, 1, 0), frame.line(y = 143), "line 143: row 1 of tile 0x01")
    }

    @Test
    fun spritePartlyLeftOfTheScreen_showsItsRightColumns() {
        ppu.writeSprite(0, oamY = 16, oamX = 5, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 3, 3, 1, 3, 3, 3, 3),
            frame.line(y = 0),
            "line 0: pixels 3-7 of row 0 of tile 0x01, then background",
        )
    }

    @Test
    fun spritePartlyRightOfTheScreen_showsItsLeftColumns() {
        ppu.writeSprite(0, oamY = 16, oamX = 166, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 3, 3, 3, 3, 3, 1, 0),
            frame.line(y = 0, x = 152),
            "line 0 from x = 152: background, then pixels 0-1 of row 0 of tile 0x01",
        )
    }

    @Test
    fun oamX0_hidesTheSpriteOffTheLeftEdge() {
        ppu.writeSprite(0, oamY = 16, oamX = 1, tile = 0x02)
        ppu.tick(DOTS_PER_FRAME)
        val visible = frames.removeFirst()
        ppu.writeSprite(0, oamY = 16, oamX = 0, tile = 0x02)

        val hidden = ppu.renderFrame(frames)

        assertEquals(
            listOf(setOf(0, 1, 3), setOf(3)),
            listOf(visible.distinctShades(), hidden.distinctShades()),
            "with X = 1 the last column of tile 0x02 shows; with X = 0 only the background",
        )
    }

    @Test
    fun oamX168_hidesTheSpriteOffTheRightEdge() {
        ppu.writeSprite(0, oamY = 16, oamX = 167, tile = 0x02)
        ppu.tick(DOTS_PER_FRAME)
        val visible = frames.removeFirst()
        ppu.writeSprite(0, oamY = 16, oamX = 168, tile = 0x02)

        val hidden = ppu.renderFrame(frames)

        assertEquals(
            listOf(setOf(0, 3), setOf(3)),
            listOf(visible.distinctShades(), hidden.distinctShades()),
            "with X = 167 the first column of tile 0x02 shows; with X = 168 only the background",
        )
    }

    // Flips

    @Test
    fun flipX_mirrorsTheColumns() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01, flags = 0x20)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(3, 1, 3, 3, 3, 3, 0, 1), frame.line(y = 0), "line 0: row 0 of tile 0x01, right to left")
    }

    @Test
    fun flipY_mirrorsTheRows() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01, flags = 0x40)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(1, 3, 0, 0, 3, 0, 0, 0), listOf(1, 0, 3, 3, 3, 3, 1, 3)),
            listOf(frame.line(y = 0), frame.line(y = 7)),
            "line 0: row 7 of tile 0x01; line 7: row 0",
        )
    }

    @Test
    fun flipXAndY_mirrorsBoth() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01, flags = 0x60)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 0, 0, 3, 0, 0, 3, 1), frame.line(y = 0), "line 0: row 7 of tile 0x01, right to left")
    }

    // 8x16

    @Test
    fun tallSprite_drawsTheNextTileBelow() {
        ppu.write(LCDC, TALL_SPRITES_ON)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(
                listOf(0, 3, 3, 0, 1, 1, 3, 0),
                listOf(1, 3, 0, 3, 0, 3, 0, 1),
                listOf(3, 0, 0, 1, 3, 3, 3, 3),
                listOf(3, 3, 3, 3, 3, 3, 3, 3),
            ),
            listOf(frame.line(y = 0), frame.line(y = 8), frame.line(y = 15), frame.line(y = 16)),
            "line 0: row 0 of tile 0x02; lines 8 and 15: rows 0 and 7 of tile 0x03; line 16: background",
        )
    }

    @Test
    fun tallSprite_ignoresBit0OfTheTile() {
        ppu.write(LCDC, TALL_SPRITES_ON)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x03)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(0, 3, 3, 0, 1, 1, 3, 0), listOf(1, 3, 0, 3, 0, 3, 0, 1)),
            listOf(frame.line(y = 0), frame.line(y = 8)),
            "line 0: row 0 of tile 0x02; line 8: row 0 of tile 0x03",
        )
    }

    @Test
    fun tallSpriteFlippedX_mirrorsTheColumnsOfBothTiles() {
        ppu.write(LCDC, TALL_SPRITES_ON)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x20)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(0, 3, 1, 1, 0, 3, 3, 0), listOf(1, 0, 3, 0, 3, 0, 3, 1)),
            listOf(frame.line(y = 0), frame.line(y = 8)),
            "right to left, line 0: row 0 of tile 0x02; line 8: row 0 of tile 0x03",
        )
    }

    @Test
    fun tallSpriteFlippedY_mirrorsAllSixteenRows() {
        ppu.write(LCDC, TALL_SPRITES_ON)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x40)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(3, 0, 0, 1, 3, 3, 3, 3), listOf(3, 1, 3, 1, 0, 1, 3, 1)),
            listOf(frame.line(y = 0), frame.line(y = 8)),
            "line 0: row 7 of tile 0x03; line 8: row 7 of tile 0x02",
        )
    }

    @Test
    fun tallSpriteFlippedXAndY_mirrorsBoth() {
        ppu.write(LCDC, TALL_SPRITES_ON)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x60)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(3, 3, 3, 3, 1, 0, 0, 3), listOf(0, 3, 1, 1, 0, 3, 3, 0)),
            listOf(frame.line(y = 0), frame.line(y = 15)),
            "right to left, line 0: row 7 of tile 0x03; line 15: row 0 of tile 0x02",
        )
    }

    // Tile data and palettes

    @Test
    fun signedBackgroundTileData_leavesSpriteTilesAt8000() {
        ppu.write(LCDC, 0x83)
        ppu.writeSolidTile(0x9000, 1)
        ppu.writeTile(0x9010, TILE_B)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(1, 0, 3, 3, 3, 3, 1, 3), frame.line(y = 0), "row 0 of the tile at 0x8010")
    }

    @Test
    fun paletteFlagClear_usesObp0() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 3, 3, 0, 1, 1, 3, 0), frame.line(y = 0), "colours 1 0 3 1 2 2 0 1 with OBP0 0xD2")
    }

    @Test
    fun paletteFlagSet_usesObp1() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x10)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(1, 3, 0, 1, 3, 3, 3, 1), frame.line(y = 0), "colours 1 0 3 1 2 2 0 1 with OBP1 0x36")
    }

    @Test
    fun colourIndex0_isTransparentWhateverThePaletteSays() {
        ppu.write(BGP, 0x00)
        ppu.write(OBP0, 0xFF)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 0, 3, 3, 3, 3, 0, 3),
            frame.line(y = 0),
            "colours 1 0 3 1 2 2 0 1, with every sprite colour black over a white background",
        )
    }

    @Test
    fun flagBits0To3_areIgnored() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01, flags = 0x0F)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(1, 0, 3, 3, 3, 3, 1, 3), frame.line(y = 0), "line 0: row 0 of tile 0x01 with OBP0")
    }

    // OAM DMA

    @Test
    fun lineDrawnWhileOamIsBlocked_hasNoSprites() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01)
        ppu.tick(3 * DOTS_PER_LINE)
        ppu.oam.blocked = true
        ppu.tick(DOTS_PER_LINE)
        ppu.oam.blocked = false

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(
                listOf(3, 0, 1, 3, 3, 3, 0, 3),
                listOf(3, 3, 3, 3, 3, 3, 3, 3),
                listOf(3, 3, 0, 1, 0, 3, 3, 3),
            ),
            listOf(frame.line(y = 2), frame.line(y = 3), frame.line(y = 4)),
            "line 2: row 2 of tile 0x01; line 3, drawn while blocked: background; line 4: row 4",
        )
    }

    private companion object {
        /** LCDC with the LCD, background and 8x8 sprites on, and tile data at 0x8000. */
        const val SPRITES_ON = 0x93

        /** The same with 8x16 sprites. */
        const val TALL_SPRITES_ON = 0x97
    }
}
