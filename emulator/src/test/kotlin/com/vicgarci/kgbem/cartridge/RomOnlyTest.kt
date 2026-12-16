package com.vicgarci.kgbem.cartridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RomOnlyTest {

    private val cartridge = Cartridge.fromRom(TestRom.build(type = 0x00))

    @Test
    fun fromRom_withType00_buildsRomOnly() {
        assertIs<RomOnly>(cartridge)
    }

    @Test
    fun fromRom_laterChangesToSourceArray_doNotReachCartridge() {
        val rom = TestRom.build(type = 0x00)
        val cartridge = Cartridge.fromRom(rom)

        rom[0x0000] = 0x55

        assertEquals(0x00.toUByte(), cartridge.readRom(0x0000.toUShort()))
    }

    @Test
    fun readRom_atFirstAddress_readsBank0() {
        assertEquals(0x00.toUByte(), cartridge.readRom(0x0000.toUShort()))
    }

    @Test
    fun readRom_atLastAddress_readsBank1() {
        assertEquals(0x01.toUByte(), cartridge.readRom(0x7FFF.toUShort()))
    }

    @Test
    fun readRom_atHeader_readsRomBytes() {
        assertEquals(0x00.toUByte(), cartridge.readRom(0x0147.toUShort()), "cartridge type byte")
    }

    @Test
    fun writeRom_atFirstAddress_isIgnored() {
        cartridge.writeRom(0x0000.toUShort(), 0x0A.toUByte())

        assertEquals(0x00.toUByte(), cartridge.readRom(0x0000.toUShort()))
    }

    @Test
    fun writeRom_bankSelect_doesNotSwitchBank() {
        cartridge.writeRom(0x2000.toUShort(), 0x02.toUByte())

        assertEquals(0x01.toUByte(), cartridge.readRom(0x4000.toUShort()))
    }

    @Test
    fun writeRom_atLastAddress_isIgnored() {
        cartridge.writeRom(0x7FFF.toUShort(), 0x55.toUByte())

        assertEquals(0x01.toUByte(), cartridge.readRom(0x7FFF.toUShort()))
    }

    @Test
    fun readRam_atFirstAddress_readsFF() {
        assertEquals(0xFF.toUByte(), cartridge.readRam(0xA000.toUShort()))
    }

    @Test
    fun readRam_atLastAddress_readsFF() {
        assertEquals(0xFF.toUByte(), cartridge.readRam(0xBFFF.toUShort()))
    }

    @Test
    fun writeRam_afterRamEnableValue_isIgnored() {
        cartridge.writeRom(0x0000.toUShort(), 0x0A.toUByte())

        cartridge.writeRam(0xA000.toUShort(), 0x42.toUByte())

        assertEquals(0xFF.toUByte(), cartridge.readRam(0xA000.toUShort()))
    }
}
