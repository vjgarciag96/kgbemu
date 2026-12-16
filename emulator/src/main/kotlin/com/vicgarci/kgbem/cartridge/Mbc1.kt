package com.vicgarci.kgbem.cartridge

import com.vicgarci.kgbem.cartridge.CartridgeHeader.Companion.ROM_BANK_SIZE

/**
 * A cartridge with an MBC1 memory bank controller (non-multicart wiring), [romBanks] ROM banks
 * and optional external RAM of [ramSize] bytes, per Pan Docs.
 *
 * Bank numbers are masked to the ROM's and RAM's bank counts, which are powers of two.
 */
class Mbc1 internal constructor(
    private val rom: ByteArray,
    romBanks: Int,
    ramSize: Int,
) : Cartridge {

    private val romBankMask = romBanks - 1
    private val ram = ByteArray(ramSize)
    private val ramBankMask = maxOf(ramSize / RAM_BANK_SIZE, 1) - 1

    private var ramEnabled = false
    /** 5-bit ROM bank register; never 0. */
    private var bank1 = 1
    /** 2-bit register: upper ROM bank bits, or the RAM bank in mode 1. */
    private var bank2 = 0
    /**
     * Mode 1, "advanced banking": BANK2 also selects the bank at 0x0000-0x3FFF and the RAM bank.
     */
    private var advancedBanking = false

    override fun readRom(address: UShort): UByte {
        val offset = address.toInt()
        val bank = when {
            offset < ROM_BANK_SIZE -> if (advancedBanking) bank2 shl 5 else 0
            else -> (bank2 shl 5) or bank1
        }
        return rom[(bank and romBankMask) * ROM_BANK_SIZE + (offset and ROM_OFFSET_MASK)].toUByte()
    }

    override fun writeRom(address: UShort, value: UByte) {
        val register = value.toInt()
        when (address.toInt()) {
            in RAM_ENABLE_REGISTER -> ramEnabled = register and 0x0F == RAM_ENABLE_VALUE
            in BANK1_REGISTER -> bank1 = (register and 0x1F).takeIf { it != 0 } ?: 1
            in BANK2_REGISTER -> bank2 = register and 0x03
            in MODE_REGISTER -> advancedBanking = register and 0x01 == 1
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
        val bank = if (advancedBanking) bank2 and ramBankMask else 0
        return bank * RAM_BANK_SIZE + (address.toInt() and RAM_OFFSET_MASK)
    }

    private companion object {
        const val ROM_OFFSET_MASK = ROM_BANK_SIZE - 1
        const val RAM_BANK_SIZE = 0x2000
        const val RAM_OFFSET_MASK = 0x1FFF
        const val RAM_ENABLE_VALUE = 0x0A
        val RAM_ENABLE_REGISTER = 0x0000..0x1FFF
        val BANK1_REGISTER = 0x2000..0x3FFF
        val BANK2_REGISTER = 0x4000..0x5FFF
        val MODE_REGISTER = 0x6000..0x7FFF
    }
}
