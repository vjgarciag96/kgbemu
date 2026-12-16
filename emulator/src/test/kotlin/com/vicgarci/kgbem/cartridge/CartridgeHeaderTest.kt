package com.vicgarci.kgbem.cartridge

import com.vicgarci.kgbem.cartridge.CartridgeHeader.Mapper
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CartridgeHeaderTest {

    @Test
    fun type00_isRomOnlyWithoutRam() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x00))

        assertEquals(CartridgeHeader(Mapper.ROM_ONLY, romBanks = 2, ramSize = 0), header)
    }

    @Test
    fun type00_ignoresRamSizeCode() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x00, ramSizeCode = 0x03))

        assertEquals(0, header.ramSize)
    }

    @Test
    fun type01_isMbc1WithoutRam() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x01))

        assertEquals(CartridgeHeader(Mapper.MBC1, romBanks = 2, ramSize = 0), header)
    }

    @Test
    fun type01_ignoresRamSizeCode() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x01, ramSizeCode = 0x03))

        assertEquals(0, header.ramSize)
    }

    @Test
    fun type01_ignoresUnsupportedRamSizeCode() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x01, ramSizeCode = 0x04))

        assertEquals(0, header.ramSize)
    }

    @Test
    fun type02_isMbc1WithRam() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x02, ramSizeCode = 0x02))

        assertEquals(CartridgeHeader(Mapper.MBC1, romBanks = 2, ramSize = 8192), header)
    }

    @Test
    fun type03_isMbc1WithRam() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x03, ramSizeCode = 0x03))

        assertEquals(CartridgeHeader(Mapper.MBC1, romBanks = 2, ramSize = 32768), header)
    }

    @Test
    fun ramSizeCode00_withRamType_hasNoRam() {
        val header = CartridgeHeader.parse(TestRom.build(type = 0x02, ramSizeCode = 0x00))

        assertEquals(0, header.ramSize)
    }

    @Test
    fun romSizeCode01_hasFourBanks() {
        val header = CartridgeHeader.parse(TestRom.build(romSizeCode = 0x01))

        assertEquals(4, header.romBanks)
    }

    @Test
    fun romSizeCode08_has512Banks() {
        val header = CartridgeHeader.parse(TestRom.build(romSizeCode = 0x08))

        assertEquals(512, header.romBanks)
    }

    @Test
    fun unsupportedType_throwsNamingTheType() {
        val rom = TestRom.build().also { it[0x0147] = 0x13 }

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("Unsupported cartridge type 0x13", error.message)
    }

    @Test
    fun type04_justAfterSupportedTypes_throws() {
        val rom = TestRom.build().also { it[0x0147] = 0x04 }

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("Unsupported cartridge type 0x04", error.message)
    }

    @Test
    fun romSizeCode09_throws() {
        val rom = TestRom.build().also { it[0x0148] = 0x09 }

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("Unsupported ROM size code 0x09", error.message)
    }

    @Test
    fun fileOneByteShorterThanHeaderDeclares_throws() {
        val rom = TestRom.build(romSizeCode = 0x01).copyOf(0xFFFF)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("ROM is 65535 bytes but its header declares 65536", error.message)
    }

    @Test
    fun fileOneBankLongerThanHeaderDeclares_throws() {
        val rom = TestRom.build(romSizeCode = 0x01).copyOf(0x14000)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("ROM is 81920 bytes but its header declares 65536", error.message)
    }

    @Test
    fun ramSizeCode01_withRamType_throws() {
        val rom = TestRom.build(type = 0x02, ramSizeCode = 0x01)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("Unsupported RAM size code 0x01 for MBC1", error.message)
    }

    @Test
    fun ramSizeCode04_withRamType_throws() {
        val rom = TestRom.build(type = 0x02, ramSizeCode = 0x04)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertContains(error.message.orEmpty(), "0x04")
    }

    @Test
    fun ramSizeCode05_withRamType_throws() {
        val rom = TestRom.build(type = 0x03, ramSizeCode = 0x05)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertContains(error.message.orEmpty(), "0x05")
    }

    @Test
    fun fileShorterThanHeader_throws() {
        val error = assertFailsWith<IllegalArgumentException> {
            CartridgeHeader.parse(ByteArray(0x014F))
        }

        assertEquals("ROM of 335 bytes is too small to hold a cartridge header", error.message)
    }

    @Test
    fun fileJustLongEnoughForHeader_isCheckedAgainstDeclaredSize() {
        val error = assertFailsWith<IllegalArgumentException> {
            CartridgeHeader.parse(ByteArray(0x0150))
        }

        assertEquals("ROM is 336 bytes but its header declares 32768", error.message)
    }

    @Test
    fun romOnlyLargerThan32KB_throws() {
        val rom = TestRom.build(type = 0x00, romSizeCode = 0x01)

        val error = assertFailsWith<IllegalArgumentException> { CartridgeHeader.parse(rom) }

        assertEquals("ROM-only cartridge must be 32 KB, header declares 65536", error.message)
    }
}
