package com.vicgarci.kgbem.cartridge

/**
 * The parts of a cartridge header (0x0147-0x0149) that decide how the cartridge is wired: its
 * memory bank controller, ROM size and external RAM size.
 *
 * @property romBanks number of 16 KB ROM banks.
 * @property ramSize external RAM size in bytes; 0 for types without RAM, whatever 0x0149 says.
 * @property hasClock whether the cartridge has a real-time clock, which only MBC3 types can.
 */
data class CartridgeHeader(
    val mapper: Mapper,
    val romBanks: Int,
    val ramSize: Int,
    val hasClock: Boolean = false,
) {

    enum class Mapper { ROM_ONLY, MBC1, MBC3, MBC5 }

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
                0x0F, 0x11 -> Mapper.MBC3 to false
                0x10, 0x12, 0x13 -> Mapper.MBC3 to true
                // 0x1C-0x1E also have a rumble motor.
                0x19, 0x1C -> Mapper.MBC5 to false
                0x1A, 0x1B, 0x1D, 0x1E -> Mapper.MBC5 to true
                else -> throw IllegalArgumentException("Unsupported cartridge type ${type.hex()}")
            }

            val romSizeCode = rom.byteAt(ROM_SIZE)
            require(romSizeCode <= MAX_ROM_SIZE_CODE) {
                "Unsupported ROM size code ${romSizeCode.hex()}"
            }
            val addressesAtMost2Mb = mapper == Mapper.MBC1 || mapper == Mapper.MBC3
            require(!addressesAtMost2Mb || romSizeCode <= MAX_2_MB_ROM_SIZE_CODE) {
                "$mapper addresses at most 2 MB, header declares ROM size code ${romSizeCode.hex()}"
            }
            val romSize = MIN_ROM_SIZE shl romSizeCode
            require(mapper != Mapper.ROM_ONLY || romSize == MIN_ROM_SIZE) {
                "ROM-only cartridge must be 32 KB, header declares $romSize"
            }
            require(rom.size == romSize) {
                "ROM is ${rom.size} bytes but its header declares $romSize"
            }

            return CartridgeHeader(
                mapper = mapper,
                romBanks = romSize / ROM_BANK_SIZE,
                ramSize = if (hasRam) ramSize(mapper, rom.byteAt(RAM_SIZE)) else 0,
                hasClock = type == 0x0F || type == 0x10,
            )
        }

        private fun ramSize(mapper: Mapper, code: Int): Int {
            return when {
                code == 0x00 -> 0
                code == 0x02 -> 0x2000
                code == 0x03 -> 0x8000
                code == 0x04 && mapper == Mapper.MBC5 -> 0x20000
                code == 0x05 && mapper == Mapper.MBC5 -> 0x10000
                else -> throw IllegalArgumentException(
                    "Unsupported RAM size code ${code.hex()} for $mapper",
                )
            }
        }

        private fun ByteArray.byteAt(address: Int): Int = this[address].toInt() and 0xFF

        private fun Int.hex(): String = "0x%02X".format(this)

        private const val CARTRIDGE_TYPE = 0x0147
        private const val ROM_SIZE = 0x0148
        private const val RAM_SIZE = 0x0149
        private const val HEADER_END = 0x0150
        private const val MAX_ROM_SIZE_CODE = 0x08
        /** 2 MB: MBC1 and MBC3 both have 7 bits of ROM bank number, for 128 banks. */
        private const val MAX_2_MB_ROM_SIZE_CODE = 0x06
        private const val MIN_ROM_SIZE = 0x8000

        /** Size of one ROM bank, the unit of [romBanks]. */
        internal const val ROM_BANK_SIZE = 0x4000
    }
}
