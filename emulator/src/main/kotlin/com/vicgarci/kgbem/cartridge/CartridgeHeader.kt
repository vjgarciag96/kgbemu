package com.vicgarci.kgbem.cartridge

/**
 * The parts of a cartridge header (0x0147-0x0149) that decide how the cartridge is wired: its
 * memory bank controller, ROM size and external RAM size.
 *
 * @property romBanks number of 16 KB ROM banks.
 * @property ramSize external RAM size in bytes; 0 for types without RAM, whatever 0x0149 says.
 */
data class CartridgeHeader(
    val mapper: Mapper,
    val romBanks: Int,
    val ramSize: Int,
) {

    enum class Mapper { ROM_ONLY, MBC1 }

    companion object {

        /**
         * Decodes and validates [rom]'s header, including that the file size matches the
         * declared ROM size.
         *
         * @throws IllegalArgumentException for unsupported or inconsistent headers.
         */
        fun parse(rom: ByteArray): CartridgeHeader {
            require(rom.size >= HEADER_END) {
                "ROM of ${rom.size} bytes is too small to hold a cartridge header"
            }
            val type = rom.byteAt(CARTRIDGE_TYPE)
            val (mapper, hasRam) = when (type) {
                0x00 -> Mapper.ROM_ONLY to false
                0x01 -> Mapper.MBC1 to false
                0x02, 0x03 -> Mapper.MBC1 to true
                else -> throw IllegalArgumentException("Unsupported cartridge type ${type.hex()}")
            }

            val romSizeCode = rom.byteAt(ROM_SIZE)
            require(romSizeCode <= MAX_ROM_SIZE_CODE) {
                "Unsupported ROM size code ${romSizeCode.hex()}"
            }
            require(mapper != Mapper.MBC1 || romSizeCode <= MBC1_MAX_ROM_SIZE_CODE) {
                "MBC1 addresses at most 2 MB, header declares ROM size code ${romSizeCode.hex()}"
            }
            val romSize = MIN_ROM_SIZE shl romSizeCode
            require(mapper != Mapper.ROM_ONLY || romSize == MIN_ROM_SIZE) {
                "ROM-only cartridge must be 32 KB, header declares $romSize"
            }
            require(rom.size == romSize) {
                "ROM is ${rom.size} bytes but its header declares $romSize"
            }

            val ramSize = if (hasRam) mbc1RamSize(rom.byteAt(RAM_SIZE)) else 0
            return CartridgeHeader(mapper, romBanks = romSize / ROM_BANK_SIZE, ramSize = ramSize)
        }

        private fun mbc1RamSize(code: Int): Int {
            return when (code) {
                0x00 -> 0
                0x02 -> 0x2000
                0x03 -> 0x8000
                else -> throw IllegalArgumentException("Unsupported RAM size code ${code.hex()} for MBC1")
            }
        }

        private fun ByteArray.byteAt(address: Int): Int = this[address].toInt() and 0xFF

        private fun Int.hex(): String = "0x%02X".format(this)

        private const val CARTRIDGE_TYPE = 0x0147
        private const val ROM_SIZE = 0x0148
        private const val RAM_SIZE = 0x0149
        private const val HEADER_END = 0x0150
        private const val MAX_ROM_SIZE_CODE = 0x08
        /** 2 MB: the 7 bits of BANK2 and BANK1 address 128 banks. */
        private const val MBC1_MAX_ROM_SIZE_CODE = 0x06
        private const val MIN_ROM_SIZE = 0x8000

        /** Size of one ROM bank, the unit of [romBanks]. */
        internal const val ROM_BANK_SIZE = 0x4000
    }
}
