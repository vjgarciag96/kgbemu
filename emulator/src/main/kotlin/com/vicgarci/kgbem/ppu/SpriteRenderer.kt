package com.vicgarci.kgbem.ppu

/**
 * Draws one line's sprites over its background and window. Its buffers are reused for every line.
 */
internal class SpriteRenderer(
    private val registers: LcdRegisters,
    private val videoRam: VideoRam,
    private val oam: Oam,
) {

    /** The sprites on the current line, as OAM indices, highest priority first. */
    private val lineSprites = IntArray(MAX_SPRITES_PER_LINE)

    /** The columns where a sprite of the current line already has an opaque pixel. */
    private val taken = BooleanArray(Frame.WIDTH)

    /**
     * Draws the sprites of line [ly] over [framebuffer], given the line's background colour
     * indices. While DMA blocks OAM, hardware finds no sprites in it.
     */
    fun drawLine(ly: Int, backgroundIndices: ByteArray, framebuffer: ByteArray) {
        if (!registers.spritesEnabled || oam.blocked) return
        val count = selectSprites(ly)
        taken.fill(false)
        for (i in 0 until count) {
            drawSprite(lineSprites[i], ly, backgroundIndices, framebuffer)
        }
    }

    /**
     * Fills [lineSprites] with the first sprites in OAM that cover line [ly], and returns how many.
     * Sprites off the sides of the screen count too, as hardware only looks at Y here.
     */
    private fun selectSprites(ly: Int): Int {
        var count = 0
        for (sprite in 0 until Oam.SPRITES) {
            val row = ly - oam.spriteY(sprite)
            if (row !in 0 until registers.spriteHeight) continue
            insertByX(sprite, count)
            count++
            if (count == MAX_SPRITES_PER_LINE) break
        }
        return count
    }

    /** Inserts [sprite] after those of the first [count] with the same or a smaller X. */
    private fun insertByX(sprite: Int, count: Int) {
        var position = count
        while (position > 0 && oam.spriteX(lineSprites[position - 1]) > oam.spriteX(sprite)) {
            lineSprites[position] = lineSprites[position - 1]
            position--
        }
        lineSprites[position] = sprite
    }

    private fun drawSprite(sprite: Int, ly: Int, backgroundIndices: ByteArray, framebuffer: ByteArray) {
        val height = registers.spriteHeight
        val flags = oam.flags(sprite)
        val flipX = flags and FLAG_FLIP_X != 0
        val flipY = flags and FLAG_FLIP_Y != 0
        val behindBackground = flags and FLAG_BEHIND_BACKGROUND != 0
        val palette = if (flags and FLAG_PALETTE != 0) registers.obp1 else registers.obp0
        val tileIndex = if (height == 16) oam.tileIndex(sprite) and 0xFE else oam.tileIndex(sprite)
        val tile = tileIndex * VideoRam.BYTES_PER_TILE
        val row = ly - oam.spriteY(sprite)
        val tileY = if (flipY) height - 1 - row else row

        for (column in 0 until SPRITE_WIDTH) {
            val x = oam.spriteX(sprite) + column
            if (x !in 0 until Frame.WIDTH || taken[x]) continue
            val colorIndex = videoRam.colorIndex(tile, if (flipX) SPRITE_WIDTH - 1 - column else column, tileY)
            if (colorIndex == TRANSPARENT) continue
            // Taken even when the background then hides it: a sprite below does not show instead.
            taken[x] = true
            if (behindBackground && backgroundIndices[x].toInt() != 0) continue
            framebuffer[ly * Frame.WIDTH + x] = shade(palette, colorIndex)
        }
    }

    private companion object {
        const val MAX_SPRITES_PER_LINE = 10
        const val SPRITE_WIDTH = 8
        const val TRANSPARENT = 0

        const val FLAG_BEHIND_BACKGROUND = 0x80
        const val FLAG_FLIP_Y = 0x40
        const val FLAG_FLIP_X = 0x20
        const val FLAG_PALETTE = 0x10
    }
}
