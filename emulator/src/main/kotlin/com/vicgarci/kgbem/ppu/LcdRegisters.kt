package com.vicgarci.kgbem.ppu

/**
 * The registers a line is drawn from, and what each LCDC bit means. [Ppu] writes them, the
 * renderers only read them. One shared instance, so that drawing a line allocates nothing.
 */
internal class LcdRegisters {

    var lcdc = 0
    var scy = 0
    var scx = 0
    var wy = 0
    var wx = 0
    var bgp = 0
    var obp0 = 0
    var obp1 = 0

    val lcdOn: Boolean
        get() = lcdc and LCDC_LCD_ENABLE != 0

    /** The window's tile map, as an offset into VRAM. */
    val windowTileMap: Int
        get() = if (lcdc and LCDC_WINDOW_TILE_MAP != 0) VideoRam.TILE_MAP_1 else VideoRam.TILE_MAP_0

    /** The window's own switch. It has no effect while [backgroundEnabled] is false. */
    val windowEnabled: Boolean
        get() = lcdc and LCDC_WINDOW_ENABLE != 0

    /** Whether background and window tile indices count from 0x8000, rather than being signed around 0x9000. */
    val unsignedTileData: Boolean
        get() = lcdc and LCDC_TILE_DATA != 0

    /** The background's tile map, as an offset into VRAM. */
    val backgroundTileMap: Int
        get() = if (lcdc and LCDC_BG_TILE_MAP != 0) VideoRam.TILE_MAP_1 else VideoRam.TILE_MAP_0

    val spriteHeight: Int
        get() = if (lcdc and LCDC_SPRITE_SIZE != 0) 16 else 8

    val spritesEnabled: Boolean
        get() = lcdc and LCDC_SPRITE_ENABLE != 0

    /** Whether the background and the window are drawn. */
    val backgroundEnabled: Boolean
        get() = lcdc and LCDC_BG_ENABLE != 0

    private companion object {
        const val LCDC_LCD_ENABLE = 0x80
        const val LCDC_WINDOW_TILE_MAP = 0x40
        const val LCDC_WINDOW_ENABLE = 0x20
        const val LCDC_TILE_DATA = 0x10
        const val LCDC_BG_TILE_MAP = 0x08
        const val LCDC_SPRITE_SIZE = 0x04
        const val LCDC_SPRITE_ENABLE = 0x02
        const val LCDC_BG_ENABLE = 0x01
    }
}

/** The shade the palette register value [palette] gives [colorIndex]: two bits each, index 0 lowest. */
internal fun shade(palette: Int, colorIndex: Int): Byte = ((palette ushr (colorIndex * 2)) and 3).toByte()
