package com.vicgarci.kgbem.cartridge

import com.vicgarci.kgbem.cartridge.CartridgeHeader.Companion.ROM_BANK_SIZE

/**
 * A cartridge with an MBC3 memory bank controller, [romBanks] ROM banks, optional external RAM of
 * [ramSize] bytes and an optional real-time [clock], per Pan Docs.
 *
 * Bank numbers are masked to the ROM's and RAM's bank counts, which are powers of two. The larger
 * MBC30 variant is not supported.
 */
class Mbc3 internal constructor(
    private val rom: ByteArray,
    romBanks: Int,
    ramSize: Int,
    private val clock: RealTimeClock?,
) : Cartridge {

    private val romBankMask = romBanks - 1
    private val ram = ByteArray(ramSize)
    private val ramBankMask = maxOf(ramSize / RAM_BANK_SIZE, 1) - 1

    /** Enables both the RAM and the clock registers. */
    private var ramEnabled = false
    /** 7-bit ROM bank register; never 0. */
    private var romBank = 1
    /** What 0xA000-0xBFFF shows: a RAM bank for 0x00-0x07, a clock register for 0x08-0x0C. */
    private var ramSelect = 0
    private var lastLatchWrite = 0xFF

    override fun readRom(address: UShort): UByte {
        val offset = address.toInt()
        val bank = if (offset < ROM_BANK_SIZE) 0 else romBank and romBankMask
        return rom[bank * ROM_BANK_SIZE + (offset and ROM_OFFSET_MASK)].toUByte()
    }

    override fun writeRom(address: UShort, value: UByte) {
        val register = value.toInt()
        when (address.toInt()) {
            in RAM_ENABLE_REGISTER -> ramEnabled = register and 0x0F == RAM_ENABLE_VALUE
            in ROM_BANK_REGISTER -> romBank = (register and 0x7F).takeIf { it != 0 } ?: 1
            in RAM_SELECT_REGISTER -> ramSelect = register and 0x0F
            in LATCH_REGISTER -> {
                if (lastLatchWrite == 0x00 && register == 0x01) clock?.latch()
                lastLatchWrite = register
            }
        }
    }

    override fun readRam(address: UShort): UByte {
        return when {
            !ramEnabled -> OPEN_BUS
            ramSelect >= FIRST_CLOCK_REGISTER ->
                clock?.read(ramSelect - FIRST_CLOCK_REGISTER) ?: OPEN_BUS
            ram.isEmpty() -> OPEN_BUS
            else -> ram[ramIndex(address)].toUByte()
        }
    }

    override fun writeRam(address: UShort, value: UByte) {
        when {
            !ramEnabled -> Unit
            ramSelect >= FIRST_CLOCK_REGISTER ->
                clock?.write(ramSelect - FIRST_CLOCK_REGISTER, value)
            ram.isEmpty() -> Unit
            else -> ram[ramIndex(address)] = value.toByte()
        }
    }

    override fun tick(tCycles: Int) {
        clock?.tick(tCycles)
    }

    private fun ramIndex(address: UShort): Int {
        return (ramSelect and ramBankMask) * RAM_BANK_SIZE + (address.toInt() and RAM_OFFSET_MASK)
    }

    private companion object {
        const val ROM_OFFSET_MASK = ROM_BANK_SIZE - 1
        const val RAM_BANK_SIZE = 0x2000
        const val RAM_OFFSET_MASK = 0x1FFF
        const val RAM_ENABLE_VALUE = 0x0A
        const val FIRST_CLOCK_REGISTER = 0x08
        val OPEN_BUS = 0xFF.toUByte()
        val RAM_ENABLE_REGISTER = 0x0000..0x1FFF
        val ROM_BANK_REGISTER = 0x2000..0x3FFF
        val RAM_SELECT_REGISTER = 0x4000..0x5FFF
        val LATCH_REGISTER = 0x6000..0x7FFF
    }
}
