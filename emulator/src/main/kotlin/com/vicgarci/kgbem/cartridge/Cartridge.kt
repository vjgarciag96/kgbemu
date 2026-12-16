package com.vicgarci.kgbem.cartridge

/**
 * A game cartridge as the CPU sees it: ROM at 0x0000-0x7FFF, where writes go to the memory bank
 * controller's registers, and external RAM at 0xA000-0xBFFF.
 */
sealed interface Cartridge {

    /** Reads 0x0000-0x7FFF. */
    fun readRom(address: UShort): UByte

    /** Writes 0x0000-0x7FFF: memory bank controller registers, never the ROM itself. */
    fun writeRom(address: UShort, value: UByte)

    /** Reads 0xA000-0xBFFF; 0xFF when the RAM is absent or disabled. */
    fun readRam(address: UShort): UByte

    /** Writes 0xA000-0xBFFF; ignored when the RAM is absent or disabled. */
    fun writeRam(address: UShort, value: UByte)

    companion object {

        /**
         * Builds the cartridge described by [rom]'s header.
         *
         * @throws IllegalArgumentException for unsupported or inconsistent headers.
         */
        fun fromRom(rom: ByteArray): Cartridge {
            val header = CartridgeHeader.parse(rom)
            return when (header.mapper) {
                CartridgeHeader.Mapper.ROM_ONLY -> RomOnly(rom)
                CartridgeHeader.Mapper.MBC1 -> Mbc1(rom, header.romBanks, header.ramSize)
            }
        }
    }
}
