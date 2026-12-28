package com.vicgarci.kgbem.cartridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * ROMs come from [TestRom], so every byte of a ROM bank reads as that bank's number (truncated to
 * a byte) unless a test sets a marker byte.
 */
class Mbc5Test {

    // Power-on state

    @Test
    fun fromRom_buildsMbc5() {
        assertIs<Mbc5>(mbc5(romSizeCode = FOUR_BANKS))
    }

    @Test
    fun powerOn_showsBank0ThenBank1() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        val banks = listOf(0x0000, 0x3FFF, 0x4000, 0x7FFF).map { cartridge.romByte(it) }

        assertEquals(listOf(0, 0, 1, 1), banks)
    }

    @Test
    fun powerOn_ramIsDisabled() {
        val cartridge = mbc5WithRam()

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // ROM banking

    @Test
    fun switchableArea_readsByteAtItsOffsetInSelectedBank() {
        // 0xA345 is offset 0x2345 of bank 2.
        val rom = TestRom.build(type = 0x19, romSizeCode = FOUR_BANKS)
        rom[0xA345] = 0xB6.toByte()
        val cartridge = Cartridge.fromRom(rom)

        cartridge.write(0x2000, 0x02)

        assertEquals(0xB6, cartridge.romByte(0x6345))
    }

    @Test
    fun romBankWrite_doesNotChangeFixedArea() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x03)

        assertEquals(0, cartridge.romByte(0x0000))
    }

    @Test
    fun romBankPastEndOfRom_isMaskedToBankCount() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x06)

        assertEquals(2, cartridge.romByte(0x4000))
    }

    @Test
    fun ramEnableWrite_justBeforeRomBankRange_doesNotSwitchBank() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        cartridge.write(0x1FFF, 0x02)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun ramBankWrite_justAfterRomBankRange_doesNotSwitchBank() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        cartridge.write(0x4000, 0x02)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun romBankWrite_zero_selectsBank0() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x00)

        assertEquals(0, cartridge.romByte(0x4000))
    }

    @Test
    fun lowRomBankWrite_atLastAddress_usesAllEightBits() {
        val cartridge = mbc5(romSizeCode = LARGE_ROM)

        cartridge.write(0x2FFF, 0xFE)

        assertEquals(0xFE, cartridge.romByte(0x4000))
    }

    @Test
    fun highRomBankWrite_selectsBanksFrom256() {
        val cartridge = Cartridge.fromRom(largeRomWithMarkerInBank(0x102))
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x3000, 0x01)

        assertEquals(MARKER, cartridge.romByte(0x4000))
    }

    @Test
    fun highRomBankWrite_atLastAddress_onlyBit0Counts() {
        val cartridge = Cartridge.fromRom(largeRomWithMarkerInBank(0x002))
        cartridge.write(0x2000, 0x02)
        cartridge.write(0x3000, 0x01)

        cartridge.write(0x3FFF, 0xFE)

        assertEquals(MARKER, cartridge.romByte(0x4000))
    }

    @Test
    fun lowRomBankWrite_keepsHighBit() {
        val cartridge = Cartridge.fromRom(largeRomWithMarkerInBank(0x103))
        cartridge.write(0x3000, 0x01)

        cartridge.write(0x2000, 0x03)

        assertEquals(MARKER, cartridge.romByte(0x4000))
    }

    // RAM enable (writes to 0x0000-0x1FFF)

    @Test
    fun ramEnable_atLastAddress_enablesRam() {
        val cartridge = mbc5WithRam()
        cartridge.write(0x1FFF, 0x0A)

        cartridge.writeRamByte(0xBFFF, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xBFFF))
    }

    @Test
    fun ramEnable_allEightBitsCount() {
        val cartridge = mbc5WithRam()
        cartridge.write(0x0000, 0x1A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramDisable_makesRamReadFF() {
        val cartridge = mbc5WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x00)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramWrite_whileDisabled_isDropped() {
        val cartridge = mbc5WithRam()
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x0A)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun cartridgeWithoutRam_enabledRamReadsFF() {
        val cartridge = mbc5(romSizeCode = FOUR_BANKS)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // RAM banking (writes to 0x4000-0x5FFF)

    @Test
    fun ramBankWrite_atLastAddress_switchesRamBank() {
        val cartridge = mbc5WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x5FFF, 0x01)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramBankPastEndOfRam_isMaskedToBankCount() {
        val cartridge = mbc5WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.write(0x4000, 0x01)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x4000, 0x05)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun eachRamBank_hasItsOwnCells() {
        val cartridge = mbc5WithRam(ramSizeCode = RAM_128KB)
        cartridge.write(0x0000, 0x0A)
        for (bank in 0 until 16) {
            cartridge.write(0x4000, bank)
            cartridge.writeRamByte(0xA123, 0x10 + bank)
        }

        val values = (0 until 16).map { bank ->
            cartridge.write(0x4000, bank)
            cartridge.ramByte(0xA123)
        }

        assertEquals(List(16) { 0x10 + it }, values)
    }

    @Test
    fun rumbleCartridge_motorBitDoesNotSwitchRamBank() {
        val cartridge = Cartridge.fromRom(TestRom.build(type = 0x1E, ramSizeCode = RAM_32KB))
        cartridge.write(0x0000, 0x0A)
        cartridge.write(0x4000, 0x01)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x4000, 0x09)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    private fun largeRomWithMarkerInBank(bank: Int): ByteArray {
        return TestRom.build(type = 0x19, romSizeCode = LARGE_ROM)
            .also { it[bank * 0x4000] = MARKER.toByte() }
    }

    private fun mbc5(romSizeCode: Int): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x19, romSizeCode = romSizeCode))
    }

    private fun mbc5WithRam(ramSizeCode: Int = RAM_32KB): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x1B, ramSizeCode = ramSizeCode))
    }

    private fun Cartridge.write(address: Int, value: Int) {
        writeRom(address.toUShort(), value.toUByte())
    }

    private fun Cartridge.romByte(address: Int): Int = readRom(address.toUShort()).toInt()

    private fun Cartridge.writeRamByte(address: Int, value: Int) {
        writeRam(address.toUShort(), value.toUByte())
    }

    private fun Cartridge.ramByte(address: Int): Int = readRam(address.toUShort()).toInt()

    private companion object {
        const val FOUR_BANKS = 0x01
        /** 8 MB, 512 banks: the largest MBC5 ROM. */
        const val LARGE_ROM = 0x08
        const val RAM_32KB = 0x03
        const val RAM_128KB = 0x04
        const val MARKER = 0xA5
    }
}
