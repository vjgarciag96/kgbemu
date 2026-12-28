package com.vicgarci.kgbem.cartridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * ROMs come from [TestRom], so every byte of a ROM bank reads as that bank's number (truncated to
 * a byte) unless a test sets a marker byte.
 */
class Mbc3Test {

    // Power-on state

    @Test
    fun fromRom_buildsMbc3() {
        assertIs<Mbc3>(mbc3(romSizeCode = FOUR_BANKS))
    }

    @Test
    fun powerOn_showsBank0ThenBank1() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)

        val banks = listOf(0x0000, 0x3FFF, 0x4000, 0x7FFF).map { cartridge.romByte(it) }

        assertEquals(listOf(0, 0, 1, 1), banks)
    }

    @Test
    fun powerOn_ramIsDisabled() {
        val cartridge = mbc3WithRam()

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // ROM banking

    @Test
    fun switchableArea_readsByteAtItsOffsetInSelectedBank() {
        // 0xA345 is offset 0x2345 of bank 2.
        val rom = TestRom.build(type = 0x11, romSizeCode = FOUR_BANKS)
        rom[0xA345] = 0xB6.toByte()
        val cartridge = Cartridge.fromRom(rom)

        cartridge.write(0x2000, 0x02)

        assertEquals(0xB6, cartridge.romByte(0x6345))
    }

    @Test
    fun romBankWrite_doesNotChangeFixedArea() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x03)

        assertEquals(0, cartridge.romByte(0x0000))
    }

    @Test
    fun romBankPastEndOfRom_isMaskedToBankCount() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x06)

        assertEquals(2, cartridge.romByte(0x4000))
    }

    @Test
    fun ramEnableWrite_justBeforeRomBankRange_doesNotSwitchBank() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)

        cartridge.write(0x1FFF, 0x02)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun ramBankWrite_justAfterRomBankRange_doesNotSwitchBank() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)

        cartridge.write(0x4000, 0x02)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun romBankWrite_atLastAddress_switchesBank() {
        val cartridge = mbc3(romSizeCode = LARGE_ROM)

        cartridge.write(0x3FFF, 0x7F)

        assertEquals(0x7F, cartridge.romByte(0x4000))
    }

    @Test
    fun romBankWrite_zero_selectsBank1() {
        val cartridge = mbc3(romSizeCode = LARGE_ROM)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x2000, 0x00)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun romBankWrite_0x80_selectsBank1BecauseOnlySevenBitsAreChecked() {
        val cartridge = mbc3(romSizeCode = LARGE_ROM)

        cartridge.write(0x2000, 0x80)

        assertEquals(1, cartridge.romByte(0x4000))
    }

    @Test
    fun romBanks20_40And60_areSelectableUnlikeOnMbc1() {
        val cartridge = mbc3(romSizeCode = LARGE_ROM)

        val banks = listOf(0x20, 0x40, 0x60).map {
            cartridge.write(0x2000, it)
            cartridge.romByte(0x4000)
        }

        assertEquals(listOf(0x20, 0x40, 0x60), banks)
    }

    // RAM enable (writes to 0x0000-0x1FFF)

    @Test
    fun ramEnable_atLastAddress_enablesRam() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x1FFF, 0x0A)

        cartridge.writeRamByte(0xBFFF, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xBFFF))
    }

    @Test
    fun ramEnable_onlyLowNibbleCounts() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x1A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramDisable_makesRamReadFF() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x00)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramWrite_whileDisabled_isDropped() {
        val cartridge = mbc3WithRam()
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x0A)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun cartridgeWithoutRam_enabledRamReadsFF() {
        val cartridge = mbc3(romSizeCode = FOUR_BANKS)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // RAM banking (writes to 0x4000-0x5FFF)

    @Test
    fun ramBankWrite_atLastAddress_switchesRamBank() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x5FFF, 0x01)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramBankPastEndOfRam_isMaskedToBankCount() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x0A)
        cartridge.write(0x4000, 0x01)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x4000, 0x05)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun eachRamBank_hasItsOwnCells() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x0A)
        for (bank in 0 until 4) {
            cartridge.write(0x4000, bank)
            cartridge.writeRamByte(0xA123, 0x10 + bank)
        }

        val values = (0 until 4).map { bank ->
            cartridge.write(0x4000, bank)
            cartridge.ramByte(0xA123)
        }

        assertEquals(List(4) { 0x10 + it }, values)
    }

    // Clock registers

    @Test
    fun clock_isReadThroughItsRegistersOnceLatched() {
        val cartridge = mbc3WithClock()
        cartridge.tickSeconds(3)

        cartridge.latch()

        assertEquals(3, cartridge.ramByte(0xA000))
    }

    @Test
    fun clock_withoutLatch_keepsShowingOldTime() {
        val cartridge = mbc3WithClock()
        cartridge.latch()

        cartridge.tickSeconds(3)

        assertEquals(0, cartridge.ramByte(0xA000))
    }

    @Test
    fun latch_oneWithoutZeroBefore_doesNothing() {
        val cartridge = mbc3WithClock()
        cartridge.latch()
        cartridge.tickSeconds(3)

        cartridge.write(0x6000, 0x01)

        assertEquals(0, cartridge.ramByte(0xA000))
    }

    @Test
    fun clockWrite_whileDisabled_isDropped() {
        val cartridge = mbc3WithClock()
        cartridge.write(0x0000, 0x00)
        cartridge.writeRamByte(0xA000, 0x05)
        cartridge.write(0x0000, 0x0A)

        cartridge.latch()

        assertEquals(0, cartridge.ramByte(0xA000))
    }

    @Test
    fun clockRead_whileDisabled_isFF() {
        val cartridge = mbc3WithClock()

        cartridge.write(0x0000, 0x00)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun clockRegisters_doNotTouchRam() {
        val cartridge = mbc3WithClock()
        cartridge.writeRamByte(0xA000, 0x05)

        cartridge.write(0x4000, 0x00)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun cartridgeWithoutClock_clockRegistersReadFF() {
        val cartridge = mbc3WithRam()
        cartridge.write(0x0000, 0x0A)

        cartridge.write(0x4000, 0x08)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    /** With the RAM and clock enabled and the seconds register selected. */
    private fun mbc3WithClock(): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x10, ramSizeCode = RAM_32KB)).apply {
            write(0x0000, 0x0A)
            write(0x4000, 0x08)
        }
    }

    private fun Cartridge.latch() {
        write(0x6000, 0x00)
        write(0x7FFF, 0x01)
    }

    private fun Cartridge.tickSeconds(seconds: Int) {
        repeat(seconds) { tick(4_194_304) }
    }

    private fun mbc3(romSizeCode: Int): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x11, romSizeCode = romSizeCode))
    }

    private fun mbc3WithRam(ramSizeCode: Int = RAM_32KB): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x13, ramSizeCode = ramSizeCode))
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
        /** 2 MB, 128 banks: the largest MBC3 ROM. */
        const val LARGE_ROM = 0x06
        const val RAM_32KB = 0x03
    }
}
