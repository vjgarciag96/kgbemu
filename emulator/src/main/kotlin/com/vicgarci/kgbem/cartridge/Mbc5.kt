package com.vicgarci.kgbem.cartridge

import com.vicgarci.kgbem.cartridge.CartridgeHeader.Companion.ROM_BANK_SIZE

/**
 * A cartridge with an MBC5 memory bank controller, [romBanks] ROM banks and optional external RAM
 * of [ramSize] bytes, per Pan Docs.
 *
 * Bank numbers are masked to the ROM's and RAM's bank counts, which are powers of two. Rumble is
 * not emulated: on those cartridges bit 3 of the RAM bank drives the motor, and the mask drops it
 * for their RAM sizes of up to 32 KB.
 */
class Mbc5 internal constructor(
    private val rom: ByteArray,
    romBanks: Int,
    ramSize: Int,
) : Cartridge {

    private val romBankMask = romBanks - 1
    private val ram = ByteArray(ramSize)
    private val ramBankMask = maxOf(ramSize / RAM_BANK_SIZE, 1) - 1

    private var ramEnabled = false
    /** 9-bit ROM bank, set through two registers. Unlike on other controllers, it can be 0. */
    private var romBank = 1
    /** 4-bit RAM bank register. */
    private var ramBank = 0

    override fun readRom(address: UShort): UByte {
        val offset = address.toInt()
        val bank = if (offset < ROM_BANK_SIZE) 0 else romBank and romBankMask
        return rom[bank * ROM_BANK_SIZE + (offset and ROM_OFFSET_MASK)].toUByte()
    }

    override fun writeRom(address: UShort, value: UByte) {
        val register = value.toInt()
        when (address.toInt()) {
            // Unlike on other controllers, all 8 bits count.
            in RAM_ENABLE_REGISTER -> ramEnabled = register == RAM_ENABLE_VALUE
            in ROM_BANK_LOW_REGISTER -> romBank = (romBank and 0x100) or register
            in ROM_BANK_HIGH_REGISTER ->
                romBank = ((register and 0x01) shl 8) or (romBank and 0xFF)
            in RAM_BANK_REGISTER -> ramBank = register and 0x0F
        }
    }

    override fun readRam(address: UShort): UByte {
        if (!ramAccessible) return 0xFF.toUByte()
        return ram[ramIndex(address)].toUByte()
    }

    override fun writeRam(address: UShort, value: UByte) {
        if (!ramAccessible) return
        ram[ramIndex(address)] = value.toByte()
    }

    private val ramAccessible: Boolean
        get() = ramEnabled && ram.isNotEmpty()

    private fun ramIndex(address: UShort): Int {
        return (ramBank and ramBankMask) * RAM_BANK_SIZE + (address.toInt() and RAM_OFFSET_MASK)
    }

    private companion object {
        const val ROM_OFFSET_MASK = ROM_BANK_SIZE - 1
        const val RAM_BANK_SIZE = 0x2000
        const val RAM_OFFSET_MASK = 0x1FFF
        const val RAM_ENABLE_VALUE = 0x0A
        val RAM_ENABLE_REGISTER = 0x0000..0x1FFF
        val ROM_BANK_LOW_REGISTER = 0x2000..0x2FFF
        val ROM_BANK_HIGH_REGISTER = 0x3000..0x3FFF
        val RAM_BANK_REGISTER = 0x4000..0x5FFF
    }
}
