package com.vicgarci.kgbem.ppu

import com.vicgarci.kgbem.ppu.VramFixtures.BGP_NO_FIXED_POINT
import com.vicgarci.kgbem.ppu.VramFixtures.OBP0_DISTINCT
import com.vicgarci.kgbem.ppu.VramFixtures.writeSolidTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeSprite
import com.vicgarci.kgbem.ppu.VramFixtures.writeTile
import com.vicgarci.kgbem.ppu.VramFixtures.writeTileMapEntry
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Which pixel shows where sprites meet each other and the background, and which sprites a line
 * draws at all.
 *
 * Tile n (1-3) is solid colour n, which OBP0 maps to shades 0, 1 and 3. The background is colour 1,
 * shade 3, unless a test draws [STRIPES] there: colours 0, 1, 2, 3, shades 2, 3, 0, 1.
 */
class PpuSpritePriorityTest {

    private val frames = mutableListOf<Frame>()
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = {},
        requestStatInterrupt = {},
        frameListener = { frames += it },
    ).apply {
        write(LCDC, SPRITES_ON)
        write(BGP, BGP_NO_FIXED_POINT)
        write(OBP0, OBP0_DISTINCT)
        writeSolidTile(0x8000, 1)
        writeSolidTile(0x8010, 1)
        writeSolidTile(0x8020, 2)
        writeSolidTile(0x8030, 3)
        writeTile(0x8040, STRIPES)
        writeTile(0x8050, SPRITE_OVER_STRIPES)
    }

    // Sprites and the background

    @Test
    fun behindBackground_showsOnlyOverBackgroundColour0() {
        ppu.writeTileMapEntry(0x9800, 0x04)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x05, flags = 0x80)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 3, 0, 1),
            frame.line(y = 0, count = 4),
            "sprite shade 0 over background colour 0; background shades 3, 0, 1 for colours 1, 2, 3",
        )
    }

    @Test
    fun notBehindBackground_coversEveryBackgroundColour() {
        ppu.writeTileMapEntry(0x9800, 0x04)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x05)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 0, 1, 3), frame.line(y = 0, count = 4), "sprite colours 1, 1, 2, 3 with OBP0 0xD2")
    }

    @Test
    fun behindBackground_isHiddenByWindowColours1To3() {
        ppu.writeSolidTile(0x8000, 0)
        ppu.writeTileMapEntry(0x9C00, 0x04)
        ppu.write(WX, 7)
        ppu.write(LCDC, 0xF3)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x05, flags = 0x80)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 3, 0, 1),
            frame.line(y = 0, count = 4),
            "sprite shade 0 over window colour 0; window shades 3, 0, 1 for colours 1, 2, 3",
        )
    }

    @Test
    fun backgroundDisabled_showsBehindBackgroundSpritesOverABlankScreen() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x80)
        ppu.tick(DOTS_PER_FRAME)
        val withBackground = frames.removeFirst()
        ppu.write(LCDC, 0x92)

        val withoutBackground = ppu.renderFrame(frames)

        assertEquals(
            listOf(listOf(3, 3), listOf(1, 0)),
            listOf(withBackground.line(y = 0, x = 7, count = 2), withoutBackground.line(y = 0, x = 7, count = 2)),
            "the sprite's last column and the one after it: background shade 3, then sprite shade 1 and blank",
        )
    }

    // Sprites and each other

    @Test
    fun smallerX_wins() {
        ppu.writeSprite(0, oamY = 16, oamX = 16, tile = 0x01)
        ppu.writeSprite(1, oamY = 16, oamX = 12, tile = 0x02)
        ppu.writeSprite(2, oamY = 16, oamX = 8, tile = 0x03)
        ppu.write(BGP, 0xAA)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(3, 3, 3, 3, 3, 3, 3, 3, 1, 1, 1, 1, 0, 0, 0, 0, 2),
            frame.line(y = 0, count = 17),
            "8 pixels of sprite 2, 4 of sprite 1, 4 of sprite 0, then background",
        )
    }

    @Test
    fun equalX_lowerOamIndexWins() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02)
        ppu.writeSprite(1, oamY = 16, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(1, 1, 1, 1, 1, 1, 1, 1), frame.line(y = 0), "shade 1 of sprite 0, not 0 of sprite 1")
    }

    @Test
    fun transparentPixelOfTheWinner_showsTheSpriteBelow() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x04)
        ppu.writeSprite(1, oamY = 16, oamX = 8, tile = 0x02)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(1, 0, 1, 3),
            frame.line(y = 0, count = 4),
            "sprite 1's shade 1 where sprite 0 has colour 0, then sprite 0's colours 1, 2, 3",
        )
    }

    @Test
    fun winnerHiddenBehindTheBackground_masksTheSpriteBelow() {
        ppu.writeTileMapEntry(0x9800, 0x04)
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x02, flags = 0x80)
        ppu.writeSprite(1, oamY = 16, oamX = 8, tile = 0x05)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(1, 3, 0, 1),
            frame.line(y = 0, count = 4),
            "sprite 0's shade 1 over background colour 0, then the background and never sprite 1",
        )
    }

    // Ten sprites per line

    @Test
    fun eleventhSpriteOnALine_isNotDrawn() {
        writeSprites(indices = 0..9, oamY = 16, oamX = 88)
        ppu.writeSprite(10, oamY = 16, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(3, 3, 3, 3, 3, 3, 3, 3), frame.line(y = 0), "background, though its X is the smallest")
    }

    @Test
    fun tenthSpriteOnALine_isDrawn() {
        writeSprites(indices = 0..8, oamY = 16, oamX = 88)
        ppu.writeSprite(9, oamY = 16, oamX = 8, tile = 0x01)
        ppu.writeSprite(10, oamY = 16, oamX = 24, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 3),
            listOf(frame.shadeAt(0, 0), frame.shadeAt(16, 0)),
            "the 10th sprite at x = 0, and background at x = 16 where the 11th would be",
        )
    }

    @Test
    fun spritesOffTheSides_countTowardsTheTen() {
        writeSprites(indices = 0..4, oamY = 16, oamX = 0)
        writeSprites(indices = 5..9, oamY = 16, oamX = 168)
        ppu.writeSprite(10, oamY = 16, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(3, 3, 3, 3, 3, 3, 3, 3), frame.line(y = 0), "background where the 11th sprite would be")
    }

    @Test
    fun spritesOnTheLinesAboveAndBelow_doNotCountTowardsTheTen() {
        writeSprites(indices = 0..9, oamY = 28, oamX = 88)
        writeSprites(indices = 10..19, oamY = 37, oamX = 88)
        ppu.writeSprite(20, oamY = 36, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(
            listOf(0, 0, 0, 0, 0, 0, 0, 0),
            frame.line(y = 20),
            "line 20: the sprite starting there, after ten that end on line 19 and ten that start on line 21",
        )
    }

    @Test
    fun lastOamEntry_isDrawn() {
        ppu.writeSprite(39, oamY = 16, oamX = 8, tile = 0x01)

        val frame = ppu.renderFrame(frames)

        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0), frame.line(y = 0), "colour 1 with OBP0 0xD2")
    }

    // Sprites off

    @Test
    fun spritesDisabled_areNotDrawn() {
        ppu.writeSprite(0, oamY = 16, oamX = 8, tile = 0x01)
        ppu.tick(DOTS_PER_FRAME)
        val withSprites = frames.removeFirst()
        ppu.write(LCDC, 0x91)

        val withoutSprites = ppu.renderFrame(frames)

        assertEquals(
            listOf(setOf(0, 3), setOf(3)),
            listOf(withSprites.distinctShades(), withoutSprites.distinctShades()),
            "sprite shade 0 and background shade 3, then only the background",
        )
    }

    /** Writes a sprite of colour 2 at the same position to each of the OAM [indices]. */
    private fun writeSprites(indices: IntRange, oamY: Int, oamX: Int) {
        indices.forEach { ppu.writeSprite(it, oamY, oamX, tile = 0x02) }
    }

    private companion object {
        /** LCDC with the LCD, background and 8x8 sprites on, and tile data at 0x8000. */
        const val SPRITES_ON = 0x93

        val STRIPES = List(8) { "01230123" }

        /** Opaque, and a different shade from [STRIPES] at every pixel. */
        val SPRITE_OVER_STRIPES = List(8) { "11231123" }
    }
}
