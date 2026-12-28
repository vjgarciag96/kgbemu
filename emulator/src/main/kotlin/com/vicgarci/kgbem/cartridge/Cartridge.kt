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

    /** Advances the cartridge's own hardware, if it has any, by [tCycles] T-cycles. */
    fun tick(tCycles: Int) = Unit

    companion object {

        /**
         * Builds the cartridge described by [rom]'s header, on a copy of [rom].
         *
         * @throws IllegalArgumentException for unsupported or inconsistent headers.
         */
        fun fromRom(rom: ByteArray): Cartridge {
            val header = CartridgeHeader.parse(rom)
            val image = rom.copyOf()
            return when (header.mapper) {
                CartridgeHeader.Mapper.ROM_ONLY -> RomOnly(image)
                CartridgeHeader.Mapper.MBC1 -> Mbc1(image, header.romBanks, header.ramSize)
                CartridgeHeader.Mapper.MBC3 -> Mbc3(
                    rom = image,
                    romBanks = header.romBanks,
                    ramSize = header.ramSize,
                    clock = if (header.hasClock) RealTimeClock() else null,
                )
                CartridgeHeader.Mapper.MBC5 -> Mbc5(image, header.romBanks, header.ramSize)
            }
        }
    }
}
