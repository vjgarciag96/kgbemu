package com.vicgarci.kgbem.ppu

/**
 * Object attribute memory, 0xFE00-0xFE9F: 40 sprites of 4 bytes each.
 */
internal class Oam {

    private val bytes = ByteArray(ADDRESSES.count())

    fun read(address: Int): UByte = bytes[address - ADDRESSES.first].toUByte()

    fun write(address: Int, value: UByte) {
        bytes[address - ADDRESSES.first] = value.toByte()
    }

    /** The line of the sprite's top row, which can be above the screen. OAM holds it plus 16. */
    fun spriteY(sprite: Int): Int = byteOf(sprite, 0) - 16

    /** The column of the sprite's left edge, which can be left of the screen. OAM holds it plus 8. */
    fun spriteX(sprite: Int): Int = byteOf(sprite, 1) - 8

    fun tileIndex(sprite: Int): Int = byteOf(sprite, 2)

    fun flags(sprite: Int): Int = byteOf(sprite, 3)

    private fun byteOf(sprite: Int, offset: Int): Int = bytes[sprite * BYTES_PER_SPRITE + offset].toInt() and 0xFF

    companion object {
        const val SPRITES = 40
        val ADDRESSES: IntRange = 0xFE00..0xFE9F

        private const val BYTES_PER_SPRITE = 4
    }
}
