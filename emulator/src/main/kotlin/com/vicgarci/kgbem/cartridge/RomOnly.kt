package com.vicgarci.kgbem.cartridge

/**
 * A 32 KB cartridge without memory bank controller or external RAM.
 */
class RomOnly internal constructor(
    private val rom: ByteArray,
) : Cartridge {

    override fun readRom(address: UShort): UByte = rom[address.toInt()].toUByte()

    override fun writeRom(address: UShort, value: UByte) = Unit

    override fun readRam(address: UShort): UByte = 0xFF.toUByte()

    override fun writeRam(address: UShort, value: UByte) = Unit
}
