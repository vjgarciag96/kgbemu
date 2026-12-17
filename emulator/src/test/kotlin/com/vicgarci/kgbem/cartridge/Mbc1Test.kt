package com.vicgarci.kgbem.cartridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * ROMs come from [TestRom], so every byte of a ROM bank reads as that bank's number unless a test
 * sets a marker byte.
 */
class Mbc1Test {

    // Power-on state

    @Test
    fun fromRom_withType01_buildsMbc1() {
        val cartridge = Cartridge.fromRom(TestRom.build(type = 0x01))

        assertIs<Mbc1>(cartridge)
    }

    @Test
    fun fromRom_withType03_buildsMbc1() {
        val cartridge = Cartridge.fromRom(TestRom.build(type = 0x03, ramSizeCode = RAM_32KB))

        assertIs<Mbc1>(cartridge)
    }

    @Test
    fun fromRom_laterChangesToSourceArray_doNotReachCartridge() {
        val rom = TestRom.build(type = 0x01)
        val cartridge = Cartridge.fromRom(rom)

        rom[0x4000] = 0x55

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun powerOn_switchableAreaShowsBank1() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun powerOn_fixedAreaShowsBank0() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        assertEquals(0, cartridge.romBank(0x0000))
    }

    @Test
    fun powerOn_ramIsDisabled() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // Offsets inside a bank

    @Test
    fun fixedArea_readsByteAtItsOffsetInBank0() {
        val rom = TestRom.build(type = 0x01, romSizeCode = FOUR_BANKS)
        rom[0x1234] = 0xA5.toByte()
        val cartridge = Cartridge.fromRom(rom)

        val value = cartridge.romByte(0x1234)

        assertEquals(0xA5, value)
    }

    @Test
    fun switchableArea_readsByteAtItsOffsetInSelectedBank() {
        // 0xA345 is offset 0x2345 of bank 2.
        val rom = TestRom.build(type = 0x01, romSizeCode = FOUR_BANKS)
        rom[0xA345] = 0xB6.toByte()
        val cartridge = Cartridge.fromRom(rom)
        cartridge.write(0x2000, 0x02)

        val value = cartridge.romByte(0x6345)

        assertEquals(0xB6, value)
    }

    @Test
    fun ramBank2_keepsEachOffsetInItsOwnCell() {
        val cartridge = enabledRamInMode1(ramSizeCode = RAM_32KB)
        cartridge.write(0x4000, 0x02)

        cartridge.writeRamByte(0xA123, 0x42)

        assertEquals(0x00, cartridge.ramByte(0xA000), "0xA000 of RAM bank 2 should be untouched")
    }

    @Test
    fun ramBank2_readsByteWrittenAtSameOffset() {
        val cartridge = enabledRamInMode1(ramSizeCode = RAM_32KB)
        cartridge.write(0x4000, 0x02)

        cartridge.writeRamByte(0xA123, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xA123))
    }

    // BANK1 (writes to 0x2000-0x3FFF)

    @Test
    fun bank1Write_atFirstAddress_switchesBank() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x02)

        assertEquals(2, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_atLastAddress_switchesBank() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x3FFF, 0x03)

        assertEquals(3, cartridge.romBank(0x4000))
    }

    @Test
    fun ramEnableWrite_justBeforeBank1Range_doesNotSwitchBank() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x1FFF, 0x02)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_afterAnotherBank_switchesAgain() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x2000, 0x1F)

        cartridge.write(0x2000, 0x05)

        assertEquals(5, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_highestFiveBitValue_selectsBank1F() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x2000, 0x1F)

        assertEquals(0x1F, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_zero_selectsBank1() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x2000, 0x00)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_0x20_selectsBank1BecauseOnlyFiveBitsAreChecked() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x2000, 0x20)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_ignoresBitsAboveFive() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x2000, 0xE3)

        assertEquals(3, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_zero_withBank2Set_selectsBank21() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)

        cartridge.write(0x2000, 0x00)

        assertEquals(0x21, cartridge.romBank(0x4000))
    }

    // ROM bank masking

    @Test
    fun bankInsideRom_isNotMasked() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x03)

        assertEquals(3, cartridge.romBank(0x4000))
    }

    @Test
    fun bankJustPastEndOfRom_wrapsToBank0() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x04)

        assertEquals(0, cartridge.romBank(0x4000))
    }

    @Test
    fun bankPastEndOfRom_isMaskedToBankCount() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)

        cartridge.write(0x2000, 0x05)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank2_onTwoBankRom_isMaskedAfterZeroToOneRule() {
        val cartridge = mbc1(romSizeCode = TWO_BANKS)

        cartridge.write(0x2000, 0x02)

        assertEquals(0, cartridge.romBank(0x4000))
    }

    // BANK2 (writes to 0x4000-0x5FFF)

    @Test
    fun bank2Write_atFirstAddress_providesUpperRomBankBits() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x4000, 0x01)

        assertEquals(0x22, cartridge.romBank(0x4000))
    }

    @Test
    fun bank2Write_atLastAddress_providesUpperRomBankBits() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x5FFF, 0x02)

        assertEquals(0x41, cartridge.romBank(0x4000))
    }

    @Test
    fun modeWrite_justAfterBank2Range_doesNotSetBank2() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x6000, 0x01)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank1Write_justBeforeBank2Range_doesNotSetBank2() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x3FFF, 0x21)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank2Write_keepsOnlyTwoBits() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x4000, 0xFF)

        assertEquals(0x61, cartridge.romBank(0x4000))
    }

    @Test
    fun bank2Write_zeroAfterOne_clearsUpperRomBankBits() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)

        cartridge.write(0x4000, 0x00)

        assertEquals(1, cartridge.romBank(0x4000))
    }

    @Test
    fun bank2_onSmallRom_isMaskedAway() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x4000, 0x01)

        assertEquals(2, cartridge.romBank(0x4000))
    }

    // Mode (writes to 0x6000-0x7FFF)

    @Test
    fun mode1_fixedAreaShowsBank2Bank() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x6000, 0x01)

        assertEquals(0x20, cartridge.romBank(0x0000))
    }

    @Test
    fun mode0_fixedAreaShowsBank0WhateverBank2() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)

        cartridge.write(0x4000, 0x01)

        assertEquals(0, cartridge.romBank(0x0000))
    }

    @Test
    fun mode1_fixedAreaUpToItsLastAddress() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)

        cartridge.write(0x6000, 0x01)

        assertEquals(0x20, cartridge.romBank(0x3FFF))
    }

    @Test
    fun modeWrite_atLastAddress_setsMode() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)

        cartridge.write(0x7FFF, 0x01)

        assertEquals(0x20, cartridge.romBank(0x0000))
    }

    @Test
    fun modeWrite_zeroAfterOne_returnsFixedAreaToBank0() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)
        cartridge.write(0x6000, 0x01)

        cartridge.write(0x6000, 0x00)

        assertEquals(0, cartridge.romBank(0x0000))
    }

    @Test
    fun modeWrite_onlyBit0Counts() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)
        cartridge.write(0x6000, 0x01)

        cartridge.write(0x6000, 0x02)

        assertEquals(0, cartridge.romBank(0x0000))
    }

    @Test
    fun mode1_doesNotChangeSwitchableArea() {
        val cartridge = mbc1(romSizeCode = LARGE_ROM)
        cartridge.write(0x4000, 0x01)
        cartridge.write(0x2000, 0x02)

        cartridge.write(0x6000, 0x01)

        assertEquals(0x22, cartridge.romBank(0x4000))
    }

    @Test
    fun mode1_onSmallRom_masksFixedAreaBank() {
        val cartridge = mbc1(romSizeCode = FOUR_BANKS)
        cartridge.write(0x4000, 0x01)

        cartridge.write(0x6000, 0x01)

        assertEquals(0, cartridge.romBank(0x0000))
    }

    // RAM enable (writes to 0x0000-0x1FFF)

    @Test
    fun ramEnable_0x0A_enablesRam() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramEnable_onlyLowNibbleCounts() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x1A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramEnable_atLastAddress_enablesRam() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x1FFF, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun bank1Write_justAfterRamEnableRange_doesNotEnableRam() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x2000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun bank1Write_justAfterRamEnableRange_doesNotDisableRam() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x2000, 0x00)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramDisable_0x00_makesRamReadFF() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x00)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramDisable_0x0B_makesRamReadFF() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x0B)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramWrite_whileDisabled_isDropped() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x0000, 0x0A)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramData_survivesDisableAndReEnable() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)
        cartridge.writeRamByte(0xA000, 0x42)
        cartridge.write(0x0000, 0x00)

        cartridge.write(0x0000, 0x0A)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramLastAddress_isRam() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xBFFF, 0x42)

        assertEquals(0x42, cartridge.ramByte(0xBFFF))
    }

    @Test
    fun ramFirstAndLastAddress_areDistinctCells() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xBFFF, 0x42)

        assertEquals(0x00, cartridge.ramByte(0xA000))
    }

    @Test
    fun mbc1WithoutRam_enabledRamReadsFF() {
        val cartridge = mbc1(romSizeCode = TWO_BANKS)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    @Test
    fun ramWithSizeCode00_enabledRamReadsFF() {
        val cartridge = mbc1WithRam(ramSizeCode = 0x00)
        cartridge.write(0x0000, 0x0A)

        cartridge.writeRamByte(0xA000, 0x42)

        assertEquals(0xFF, cartridge.ramByte(0xA000))
    }

    // RAM banking

    @Test
    fun mode1_on32KBRam_eachBank2ValueHasItsOwnRamBank() {
        val cartridge = enabledRamInMode1(ramSizeCode = RAM_32KB)
        cartridge.writeRamBank(bank = 0, value = 0x10)
        cartridge.writeRamBank(bank = 1, value = 0x11)
        cartridge.writeRamBank(bank = 2, value = 0x12)
        cartridge.writeRamBank(bank = 3, value = 0x13)

        val banks = listOf(
            cartridge.readRamBank(0),
            cartridge.readRamBank(1),
            cartridge.readRamBank(2),
            cartridge.readRamBank(3),
        )

        assertEquals(listOf(0x10, 0x11, 0x12, 0x13), banks)
    }

    @Test
    fun mode0_usesRamBank0WhateverBank2() {
        val cartridge = enabledRamInMode1(ramSizeCode = RAM_32KB)
        cartridge.writeRamBank(bank = 0, value = 0x10)
        cartridge.writeRamBank(bank = 2, value = 0x12)

        cartridge.write(0x6000, 0x00)

        assertEquals(0x10, cartridge.ramByte(0xA000))
    }

    @Test
    fun mode0_writesGoToRamBank0WhateverBank2() {
        val cartridge = mbc1WithRam(ramSizeCode = RAM_32KB)
        cartridge.write(0x0000, 0x0A)
        cartridge.write(0x4000, 0x02)
        cartridge.writeRamByte(0xA000, 0x42)

        cartridge.write(0x6000, 0x01)

        assertEquals(0x00, cartridge.ramByte(0xA000), "bank 2 in mode 1 should be untouched")
    }

    @Test
    fun mode1_on8KBRam_bank2IsMaskedToBank0() {
        val cartridge = enabledRamInMode1(ramSizeCode = RAM_8KB)
        cartridge.writeRamBank(bank = 0, value = 0x42)

        cartridge.write(0x4000, 0x01)

        assertEquals(0x42, cartridge.ramByte(0xA000))
    }

    private fun mbc1(romSizeCode: Int): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x01, romSizeCode = romSizeCode))
    }

    private fun mbc1WithRam(ramSizeCode: Int): Cartridge {
        return Cartridge.fromRom(TestRom.build(type = 0x03, ramSizeCode = ramSizeCode))
    }

    private fun enabledRamInMode1(ramSizeCode: Int): Cartridge {
        return mbc1WithRam(ramSizeCode).apply {
            write(0x0000, 0x0A)
            write(0x6000, 0x01)
        }
    }

    private fun Cartridge.write(address: Int, value: Int) {
        writeRom(address.toUShort(), value.toUByte())
    }

    private fun Cartridge.romBank(address: Int): Int = readRom(address.toUShort()).toInt()

    private fun Cartridge.romByte(address: Int): Int = readRom(address.toUShort()).toInt()

    private fun Cartridge.writeRamByte(address: Int, value: Int) {
        writeRam(address.toUShort(), value.toUByte())
    }

    private fun Cartridge.ramByte(address: Int): Int = readRam(address.toUShort()).toInt()

    private fun Cartridge.writeRamBank(bank: Int, value: Int) {
        write(0x4000, bank)
        writeRamByte(0xA000, value)
    }

    private fun Cartridge.readRamBank(bank: Int): Int {
        write(0x4000, bank)
        return ramByte(0xA000)
    }

    private companion object {
        const val TWO_BANKS = 0x00
        const val FOUR_BANKS = 0x01
        /** 2 MB, 128 banks: the largest MBC1 ROM, so every BANK2 bit is significant. */
        const val LARGE_ROM = 0x06
        const val RAM_8KB = 0x02
        const val RAM_32KB = 0x03
    }
}
