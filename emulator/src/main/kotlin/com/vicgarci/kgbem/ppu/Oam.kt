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

    companion object {
        val ADDRESSES: IntRange = 0xFE00..0xFE9F
    }
}
