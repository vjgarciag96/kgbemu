package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.cartridge.TestRom
import com.vicgarci.kgbem.ppu.Frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MemoryBusTest {

    private val transferredBytes = mutableListOf<UByte>()
    private val memoryBus = MemoryBus(serialListener = { transferredBytes.add(it) })

    @Test
    fun serialTransferStart_deliversSerialDataToListener() {
        memoryBus.writeByte(SB, 0x41.toUByte())

        memoryBus.writeByte(SC, 0x81.toUByte())

        assertEquals(listOf(0x41.toUByte()), transferredBytes)
    }

    @Test
    fun serialTransferStart_completesTransferImmediately() {
        memoryBus.writeByte(SC, 0x81.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(SC))
    }

    @Test
    fun serialControlWithoutTransferStart_doesNotDeliverSerialData() {
        memoryBus.writeByte(SB, 0x41.toUByte())

        memoryBus.writeByte(SC, 0x01.toUByte())

        assertEquals(emptyList(), transferredBytes)
    }

    @Test
    fun serialControlWithoutTransferStart_isStored() {
        memoryBus.writeByte(SC, 0x01.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(SC))
    }

    @Test
    fun loadRom_romOnly_readsRomAtFirstAddress() {
        memoryBus.loadRom(TestRom.build(type = 0x00).also { it[0x0000] = 0x31 })

        assertEquals(0x31.toUByte(), memoryBus.readByte(0x0000.toUShort()))
    }

    @Test
    fun loadRom_romOnly_readsRomAtLastAddress() {
        memoryBus.loadRom(TestRom.build(type = 0x00).also { it[0x7FFF] = 0xFE.toByte() })

        assertEquals(0xFE.toUByte(), memoryBus.readByte(0x7FFF.toUShort()))
    }

    @Test
    fun loadRom_ignoresLaterWritesToRomArea() {
        memoryBus.loadRom(TestRom.build(type = 0x00))

        memoryBus.writeByte(0x2000.toUShort(), 0x12.toUByte())

        assertEquals(0x00.toUByte(), memoryBus.readByte(0x2000.toUShort()))
    }

    @Test
    fun loadRom_ignoresWriteToLastRomAddress() {
        memoryBus.loadRom(TestRom.build(type = 0x00))

        memoryBus.writeByte(0x7FFF.toUShort(), 0x12.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(0x7FFF.toUShort()))
    }

    @Test
    fun loadRom_keepsWritesOutsideRomArea() {
        memoryBus.loadRom(TestRom.build(type = 0x00))

        memoryBus.writeByte(0x8000.toUShort(), 0x01.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(0x8000.toUShort()))
    }

    @Test
    fun loadRom_withSizeMismatchingHeader_throws() {
        assertFailsWith<IllegalArgumentException> {
            memoryBus.loadRom(TestRom.build().copyOf(0x8001))
        }
    }

    @Test
    fun loadRom_withUnsupportedType_throwsNamingTheType() {
        val rom = TestRom.build().also { it[0x0147] = 0x20 }

        val error = assertFailsWith<IllegalArgumentException> { memoryBus.loadRom(rom) }

        assertEquals("Unsupported cartridge type 0x20", error.message)
    }

    @Test
    fun tick_advancesTheCartridgeClock() {
        memoryBus.loadRom(TestRom.build(type = 0x0F))
        memoryBus.writeByte(0x0000.toUShort(), 0x0A.toUByte())
        memoryBus.writeByte(0x4000.toUShort(), 0x08.toUByte())

        memoryBus.tick(4_194_304)

        memoryBus.writeByte(0x6000.toUShort(), 0x00.toUByte())
        memoryBus.writeByte(0x6000.toUShort(), 0x01.toUByte())
        assertEquals(0x01.toUByte(), memoryBus.readByte(0xA000.toUShort()))
    }

    @Test
    fun loadRom_secondRom_replacesCartridge() {
        memoryBus.loadRom(TestRom.build(type = 0x00).also { it[0x0000] = 0x31 })

        memoryBus.loadRom(TestRom.build(type = 0x00).also { it[0x0000] = 0x32 })

        assertEquals(0x32.toUByte(), memoryBus.readByte(0x0000.toUShort()))
    }

    @Test
    fun loadRom_mbc1_romAreaWritesSwitchBanks() {
        memoryBus.loadRom(TestRom.build(type = 0x01, romSizeCode = 0x01))

        memoryBus.writeByte(0x2000.toUShort(), 0x02.toUByte())

        assertEquals(0x02.toUByte(), memoryBus.readByte(0x4000.toUShort()))
    }

    @Test
    fun withoutRom_romAreaReadsFF() {
        val value = memoryBus.readByte(0x0000.toUShort())

        assertEquals(0xFF.toUByte(), value)
    }

    @Test
    fun withoutRom_externalRamReadsFF() {
        val value = memoryBus.readByte(0xA000.toUShort())

        assertEquals(0xFF.toUByte(), value)
    }

    // Region boundaries: a write then a read round-trips at both ends of each RAM region

    @Test
    fun videoRam_firstAddress_roundTrips() = assertRoundTrips(0x8000)

    @Test
    fun videoRam_lastAddress_roundTrips() = assertRoundTrips(0x9FFF)

    @Test
    fun workRam_firstAddress_roundTrips() = assertRoundTrips(0xC000)

    @Test
    fun workRam_lastAddress_roundTrips() = assertRoundTrips(0xDFFF)

    @Test
    fun objectAttributeMemory_firstAddress_roundTrips() = assertRoundTrips(0xFE00)

    @Test
    fun objectAttributeMemory_lastAddress_roundTrips() = assertRoundTrips(0xFE9F)

    @Test
    fun highRam_firstAddress_roundTrips() = assertRoundTrips(0xFF80)

    @Test
    fun highRam_lastAddress_roundTrips() = assertRoundTrips(0xFFFE)

    @Test
    fun interruptEnable_roundTrips() = assertRoundTrips(0xFFFF)

    @Test
    fun serialData_roundTrips() = assertRoundTrips(0xFF01)

    @Test
    fun lcdControl_roundTrips() = assertRoundTrips(0xFF40)

    @Test
    fun lastIoRegister_roundTrips() = assertRoundTrips(0xFF7F)

    @Test
    fun interruptFlags_isStoredAsWritten() = assertRoundTrips(0xFF0F)

    @Test
    fun regionBoundaries_areSeparateCells() {
        memoryBus.writeByte(0x8000.toUShort(), 0x01.toUByte())
        memoryBus.writeByte(0x9FFF.toUShort(), 0x02.toUByte())
        memoryBus.writeByte(0xC000.toUShort(), 0x03.toUByte())
        memoryBus.writeByte(0xDFFF.toUShort(), 0x04.toUByte())
        memoryBus.writeByte(0xFE00.toUShort(), 0x05.toUByte())
        memoryBus.writeByte(0xFE9F.toUShort(), 0x06.toUByte())
        memoryBus.writeByte(0xFF01.toUShort(), 0x07.toUByte())
        memoryBus.writeByte(0xFF7F.toUShort(), 0x08.toUByte())
        memoryBus.writeByte(0xFF80.toUShort(), 0x09.toUByte())
        memoryBus.writeByte(0xFFFE.toUShort(), 0x0A.toUByte())
        memoryBus.writeByte(0xFFFF.toUShort(), 0x0B.toUByte())

        val values = listOf(
            memoryBus.readByte(0x8000.toUShort()),
            memoryBus.readByte(0x9FFF.toUShort()),
            memoryBus.readByte(0xC000.toUShort()),
            memoryBus.readByte(0xDFFF.toUShort()),
            memoryBus.readByte(0xFE00.toUShort()),
            memoryBus.readByte(0xFE9F.toUShort()),
            memoryBus.readByte(0xFF01.toUShort()),
            memoryBus.readByte(0xFF7F.toUShort()),
            memoryBus.readByte(0xFF80.toUShort()),
            memoryBus.readByte(0xFFFE.toUShort()),
            memoryBus.readByte(0xFFFF.toUShort()),
        )

        assertEquals(
            listOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B).map { it.toUByte() },
            values,
        )
    }

    // Echo RAM

    @Test
    fun echoRam_firstAddress_writeReachesWorkRam() {
        memoryBus.writeByte(0xE000.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xC000.toUShort()))
    }

    @Test
    fun echoRam_firstAddress_readsWorkRam() {
        memoryBus.writeByte(0xC000.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xE000.toUShort()))
    }

    @Test
    fun echoRam_lastAddress_writeReachesWorkRam() {
        memoryBus.writeByte(0xFDFF.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xDDFF.toUShort()))
    }

    @Test
    fun echoRam_lastAddress_readsWorkRam() {
        memoryBus.writeByte(0xDDFF.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xFDFF.toUShort()))
    }

    @Test
    fun objectAttributeMemory_justAfterEchoRam_isNotEcho() {
        memoryBus.writeByte(0xFE00.toUShort(), 0x42.toUByte())

        assertEquals(0x00.toUByte(), memoryBus.readByte(0xDE00.toUShort()))
    }

    // Unusable area

    @Test
    fun unusable_firstAddress_readsFFAfterWrite() {
        memoryBus.writeByte(0xFEA0.toUShort(), 0x42.toUByte())

        assertEquals(0xFF.toUByte(), memoryBus.readByte(0xFEA0.toUShort()))
    }

    @Test
    fun unusable_lastAddress_readsFFAfterWrite() {
        memoryBus.writeByte(0xFEFF.toUShort(), 0x42.toUByte())

        assertEquals(0xFF.toUByte(), memoryBus.readByte(0xFEFF.toUShort()))
    }

    @Test
    fun unusable_writes_reachNoOtherRegister() {
        memoryBus.writeByte(IE, 0x11.toUByte())

        memoryBus.writeByte(0xFEA0.toUShort(), 0x42.toUByte())

        assertEquals(0x11.toUByte(), memoryBus.readByte(IE))
    }

    // PPU

    @Test
    fun ly_postBoot_readsZero() {
        assertEquals(0x00.toUByte(), memoryBus.readByte(LY))
    }

    @Test
    fun ly_after456TCycles_readsOne() {
        memoryBus.tick(456)

        assertEquals(0x01.toUByte(), memoryBus.readByte(LY))
    }

    @Test
    fun ly_ignoresWrites() {
        memoryBus.writeByte(LY, 0x90.toUByte())

        assertEquals(0x00.toUByte(), memoryBus.readByte(LY))
    }

    @Test
    fun lcdControl_postBoot_reads91() {
        assertEquals(0x91.toUByte(), memoryBus.readByte(LCDC))
    }

    @Test
    fun bgp_postBoot_readsFC() {
        assertEquals(0xFC.toUByte(), memoryBus.readByte(BGP))
    }

    @Test
    fun stat_postBoot_reads86() {
        assertEquals(0x86.toUByte(), memoryBus.readByte(STAT))
    }

    @Test
    fun tick_toLine144_setsVBlankFlag() {
        memoryBus.tick(144 * 456)

        assertEquals(0x01.toUByte(), memoryBus.readByte(IF), "IF with only the V-Blank bit (0) set")
    }

    @Test
    fun tick_toEndOfLine143_leavesInterruptFlagClear() {
        memoryBus.tick(144 * 456 - 1)

        assertEquals(0x00.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun vBlank_clearedByCpu_isRequestedAgainNextFrame() {
        memoryBus.tick(144 * 456)
        memoryBus.writeByte(IF, 0x00.toUByte())

        memoryBus.tick(70_224)

        assertEquals(0x01.toUByte(), memoryBus.readByte(IF), "IF with only the V-Blank bit (0) set")
    }

    @Test
    fun statWrite_enablingActiveMode2_setsStatFlag() {
        memoryBus.writeByte(STAT, 0x20.toUByte())

        assertEquals(0x02.toUByte(), memoryBus.readByte(IF), "IF with only the STAT bit (1) set")
    }

    @Test
    fun videoRam_writtenThroughBus_isRendered() {
        val frames = mutableListOf<Frame>()
        val bus = MemoryBus(frameListener = { frames += it })
        bus.writeByte(BGP, 0x4E.toUByte())
        bus.writeByte(0x8000.toUShort(), 0x80.toUByte())
        bus.writeByte(0x8001.toUShort(), 0x40.toUByte())

        bus.tick(144 * 456)

        assertEquals(
            listOf(3, 0, 2),
            listOf(frames.single().shadeAt(0, 0), frames.single().shadeAt(1, 0), frames.single().shadeAt(2, 0)),
            "colours 1, 2 and 0 of tile 0 (low bitplane byte first) with BGP 0x4E",
        )
    }

    @Test
    fun sprite_writtenThroughBus_isRendered() {
        val frames = mutableListOf<Frame>()
        val bus = MemoryBus(frameListener = { frames += it })
        bus.writeByte(LCDC, 0x93.toUByte())
        bus.writeByte(OBP0, 0xD2.toUByte())
        bus.writeByte(0x8010.toUShort(), 0x80.toUByte())
        bus.writeByte(0x8011.toUShort(), 0x40.toUByte())
        bus.writeByte(0xFE00.toUShort(), 0x10.toUByte())
        bus.writeByte(0xFE01.toUShort(), 0x0A.toUByte())
        bus.writeByte(0xFE02.toUShort(), 0x01.toUByte())
        bus.writeByte(0xFE03.toUShort(), 0x40.toUByte())
        bus.writeByte(BGP, 0xFF.toUByte())

        bus.tick(144 * 456)

        assertEquals(
            listOf(3, 0, 1, 3),
            frames.single().let { listOf(it.shadeAt(1, 7), it.shadeAt(2, 7), it.shadeAt(3, 7), it.shadeAt(4, 7)) },
            "line 7 from x = 1: background, colours 1 and 2 of tile 1 flipped vertically, background",
        )
    }

    @Test
    fun scy_roundTrips() = assertRoundTrips(0xFF42)

    @Test
    fun bgp_roundTrips() = assertRoundTrips(0xFF47)

    @Test
    fun dma_roundTrips() = assertRoundTrips(0xFF46)

    @Test
    fun obp0_roundTrips() = assertRoundTrips(0xFF48)

    @Test
    fun obp1_roundTrips() = assertRoundTrips(0xFF49)

    @Test
    fun wy_roundTrips() = assertRoundTrips(0xFF4A)

    @Test
    fun wx_roundTrips() = assertRoundTrips(0xFF4B)

    @Test
    fun lyc_nextToLy_roundTrips() = assertRoundTrips(0xFF45)

    @Test
    fun register_justBeforeLy_roundTrips() = assertRoundTrips(0xFF43)

    // OAM DMA

    @Test
    fun dma_postBoot_readsFF() {
        assertEquals(0xFF.toUByte(), memoryBus.readByte(DMA))
    }

    @Test
    fun dma_fromRom_copies160Bytes() {
        val rom = TestRom.build().also { it.writeDmaBytes(0x1200) }
        memoryBus.loadRom(rom)

        runDma(page = 0x12)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun dma_fromVideoRam_copies160Bytes() {
        writeDmaBytes(0x8000)

        runDma(page = 0x80)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun dma_fromCartridgeRam_copies160Bytes() {
        memoryBus.loadRom(TestRom.build(type = 0x03, ramSizeCode = 0x02))
        memoryBus.writeByte(0x0000.toUShort(), 0x0A.toUByte())
        writeDmaBytes(0xA000)

        runDma(page = 0xA0)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun dma_fromWorkRam_copies160Bytes() {
        writeDmaBytes(0xC100)

        runDma(page = 0xC1)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun dma_fromPageFE_copiesWorkRamAtDE00() {
        writeDmaBytes(0xDE00)

        runDma(page = 0xFE)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun dma_fromPageFF_copiesWorkRamAtDF00() {
        writeDmaBytes(0xDF00)

        runDma(page = 0xFF)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun oamWrite_duringDma_isIgnored() {
        writeDmaBytes(0xC100)
        memoryBus.writeByte(DMA, 0xC1.toUByte())
        memoryBus.tick(WRITING_INSTRUCTION_T_CYCLES)
        memoryBus.writeByte(0xFE00.toUShort(), 0x42.toUByte())

        memoryBus.tick(DMA_T_CYCLES)

        assertEquals(0x01.toUByte(), memoryBus.readByte(0xFE00.toUShort()), "the byte DMA copied")
    }

    @Test
    fun oamWrite_afterDma_isStored() {
        writeDmaBytes(0xC100)
        runDma(page = 0xC1)

        memoryBus.writeByte(0xFE00.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xFE00.toUShort()))
    }

    @Test
    fun duringDma_onlyOamIsBlocked() {
        memoryBus.loadRom(TestRom.build(type = 0x00).also { it[0x0000] = 0x31 })
        memoryBus.writeByte(0x8000.toUShort(), 0x32.toUByte())
        memoryBus.writeByte(0xC000.toUShort(), 0x33.toUByte())
        memoryBus.writeByte(0xFF80.toUShort(), 0x34.toUByte())
        memoryBus.writeByte(DMA, 0xC1.toUByte())
        memoryBus.tick(WRITING_INSTRUCTION_T_CYCLES)

        val values = listOf(0x0000, 0x8000, 0xC000, 0xFF80, 0xFE00).map { memoryBus.readByte(it.toUShort()) }

        assertEquals(
            listOf(0x31, 0x32, 0x33, 0x34, 0xFF).map { it.toUByte() },
            values,
            "ROM, VRAM, work RAM and high RAM as written, and OAM blocked",
        )
    }

    @Test
    fun dma_withLcdOff_finishes() {
        memoryBus.writeByte(LCDC, 0x11.toUByte())
        writeDmaBytes(0xC100)

        runDma(page = 0xC1)

        assertEquals(DMA_BYTES, readOam())
    }

    @Test
    fun linesDrawnDuringDma_haveNoSprites() {
        val frames = mutableListOf<Frame>()
        val bus = MemoryBus(frameListener = { frames += it })
        bus.writeByte(LCDC, 0x93.toUByte())
        bus.writeByte(OBP0, 0xFF.toUByte())
        (0x8010..0x801F).forEach { bus.writeByte(it.toUShort(), 0xFF.toUByte()) }
        listOf(0x10, 0x08, 0x01, 0x00).forEachIndexed { index, value ->
            bus.writeByte((0xFE00 + index).toUShort(), value.toUByte())
            bus.writeByte((0xC100 + index).toUShort(), value.toUByte())
        }
        bus.tick(2 * 456)
        bus.writeByte(DMA, 0xC1.toUByte())
        bus.tick(WRITING_INSTRUCTION_T_CYCLES)
        bus.tick(DMA_T_CYCLES)

        bus.tick(144 * 456)

        assertEquals(
            listOf(3, 0, 0, 3),
            frames.single().let { listOf(it.shadeAt(0, 1), it.shadeAt(0, 2), it.shadeAt(0, 3), it.shadeAt(0, 4)) },
            "lines 1-4 of a black sprite, with DMA from the start of line 2 to dot 196 of line 3",
        )
    }

    // KEY1 (CGB only)

    @Test
    fun key1_readsFFAfterWrite() {
        memoryBus.writeByte(KEY1, 0x01.toUByte())

        assertEquals(0xFF.toUByte(), memoryBus.readByte(KEY1))
    }

    @Test
    fun register_justBeforeKey1_roundTrips() = assertRoundTrips(0xFF4C)

    @Test
    fun register_justAfterKey1_roundTrips() = assertRoundTrips(0xFF4E)

    // Cartridge routing

    @Test
    fun lastRomAddress_readsCartridge() {
        memoryBus.loadRom(TestRom.build(type = 0x01))

        assertEquals(0x01.toUByte(), memoryBus.readByte(0x7FFF.toUShort()))
    }

    @Test
    fun externalRam_firstAddress_whileDisabled_readsFF() {
        memoryBus.loadRom(TestRom.build(type = 0x03, ramSizeCode = 0x02))
        memoryBus.writeByte(0xA000.toUShort(), 0x42.toUByte())

        assertEquals(0xFF.toUByte(), memoryBus.readByte(0xA000.toUShort()))
    }

    @Test
    fun externalRam_firstAddress_afterEnable_reachesCartridgeRam() {
        memoryBus.loadRom(TestRom.build(type = 0x03, ramSizeCode = 0x02))
        memoryBus.writeByte(0x0000.toUShort(), 0x0A.toUByte())

        memoryBus.writeByte(0xA000.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xA000.toUShort()))
    }

    @Test
    fun externalRam_lastAddress_whileDisabled_readsFF() {
        memoryBus.loadRom(TestRom.build(type = 0x03, ramSizeCode = 0x02))
        memoryBus.writeByte(0xBFFF.toUShort(), 0x42.toUByte())

        assertEquals(0xFF.toUByte(), memoryBus.readByte(0xBFFF.toUShort()))
    }

    @Test
    fun externalRam_lastAddress_afterEnable_reachesCartridgeRam() {
        memoryBus.loadRom(TestRom.build(type = 0x03, ramSizeCode = 0x02))
        memoryBus.writeByte(0x0000.toUShort(), 0x0A.toUByte())

        memoryBus.writeByte(0xBFFF.toUShort(), 0x42.toUByte())

        assertEquals(0x42.toUByte(), memoryBus.readByte(0xBFFF.toUShort()))
    }

    // Interrupt registers

    @Test
    fun setInterruptFlagBit_true_setsBitInIf() {
        memoryBus.setInterruptFlagBit(3, true)

        assertEquals(0x08.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun setInterruptFlagBit_false_clearsOnlyThatBit() {
        memoryBus.writeByte(IF, 0x1F.toUByte())

        memoryBus.setInterruptFlagBit(3, false)

        assertEquals(0x17.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun requestInterrupt_vBlank_setsOnlyBit0() {
        memoryBus.requestInterrupt(Interrupt.VBLANK)

        assertEquals(0x01.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun requestInterrupt_stat_setsOnlyBit1() {
        memoryBus.requestInterrupt(Interrupt.STAT)

        assertEquals(0x02.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun requestInterrupt_timer_setsOnlyBit2() {
        memoryBus.requestInterrupt(Interrupt.TIMER)

        assertEquals(0x04.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun requestInterrupt_keepsOtherRequestedBits() {
        memoryBus.writeByte(IF, 0x18.toUByte())

        memoryBus.requestInterrupt(Interrupt.STAT)

        assertEquals(0x1A.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun interruptPendingMask_keepsOnlyFiveInterruptBits() {
        memoryBus.writeByte(IF, 0xFF.toUByte())
        memoryBus.writeByte(IE, 0xFF.toUByte())

        assertEquals(0x1F.toUByte(), memoryBus.interruptPendingMask)
    }

    @Test
    fun anyInterruptPending_withRequestedAndEnabledInterrupt_isTrue() {
        memoryBus.setInterruptFlagBit(0, true)
        memoryBus.setInterruptEnableBit(0, true)

        assertTrue(memoryBus.anyInterruptPending())
    }

    @Test
    fun anyInterruptPending_withRequestedButDisabledInterrupt_isFalse() {
        memoryBus.setInterruptFlagBit(0, true)
        memoryBus.setInterruptEnableBit(1, true)

        assertFalse(memoryBus.anyInterruptPending())
    }

    @Test
    fun divWrite_resetsDivThroughTimer() {
        memoryBus.tick(256)

        memoryBus.writeByte(DIV, 0x55.toUByte())

        assertEquals(0x00.toUByte(), memoryBus.readByte(DIV))
    }

    @Test
    fun tacRead_isServedByTimer() {
        memoryBus.writeByte(TAC, 0x05.toUByte())

        assertEquals(0xFD.toUByte(), memoryBus.readByte(TAC))
    }

    @Test
    fun tick_withTimaOverflow_reloadsTimaFromTma() {
        memoryBus.writeByte(TIMA, 0xFF.toUByte())
        memoryBus.writeByte(TMA, 0xAB.toUByte())
        memoryBus.writeByte(TAC, 0x05.toUByte())

        memoryBus.tick(16)

        assertEquals(0xAB.toUByte(), memoryBus.readByte(TIMA))
    }

    @Test
    fun tick_withTimaOverflow_setsTimerInterruptFlag() {
        memoryBus.writeByte(TIMA, 0xFF.toUByte())
        memoryBus.writeByte(TAC, 0x05.toUByte())

        memoryBus.tick(16)

        assertEquals(0x04.toUByte(), memoryBus.readByte(IF), "IF with only the timer bit (2) set")
    }

    @Test
    fun tick_withoutTimaOverflow_leavesInterruptFlagClear() {
        memoryBus.writeByte(TAC, 0x05.toUByte())

        memoryBus.tick(16)

        assertEquals(0x00.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun p1_afterBoot_readsBothGroupsSelectedAndNothingHeld() {
        assertEquals(0xCF.toUByte(), memoryBus.readByte(P1))
    }

    @Test
    fun p1Write_changesOnlySelectBits() {
        memoryBus.writeByte(P1, 0x20.toUByte())

        assertEquals(0xEF.toUByte(), memoryBus.readByte(P1))
    }

    @Test
    fun press_pullsButtonBitLow() {
        memoryBus.writeByte(P1, 0x10.toUByte())

        memoryBus.press(JoypadButton.START)

        assertEquals(0xD7.toUByte(), memoryBus.readByte(P1))
    }

    @Test
    fun release_letsButtonBitGoHigh() {
        memoryBus.writeByte(P1, 0x10.toUByte())
        memoryBus.press(JoypadButton.START)

        memoryBus.release(JoypadButton.START)

        assertEquals(0xDF.toUByte(), memoryBus.readByte(P1))
    }

    @Test
    fun press_setsOnlyJoypadInterruptFlag() {
        memoryBus.press(JoypadButton.START)

        assertEquals(0x10.toUByte(), memoryBus.readByte(IF), "IF with only the joypad bit (4) set")
    }

    private fun writeDmaBytes(start: Int) {
        DMA_BYTES.forEachIndexed { index, value -> memoryBus.writeByte((start + index).toUShort(), value) }
    }

    /** Starts a transfer from [page] and runs it to its end. */
    private fun runDma(page: Int) {
        memoryBus.writeByte(DMA, page.toUByte())
        memoryBus.tick(WRITING_INSTRUCTION_T_CYCLES)
        memoryBus.tick(DMA_T_CYCLES)
    }

    private fun readOam(): List<UByte> = (0xFE00..0xFE9F).map { memoryBus.readByte(it.toUShort()) }

    private fun assertRoundTrips(address: Int) {
        memoryBus.writeByte(address.toUShort(), 0x42.toUByte())

        assertEquals(
            0x42.toUByte(),
            memoryBus.readByte(address.toUShort()),
            "0x%04X should read back what was written".format(address),
        )
    }

    private companion object {
        val P1 = 0xFF00.toUShort()
        val SB = 0xFF01.toUShort()
        val SC = 0xFF02.toUShort()
        val DIV = 0xFF04.toUShort()
        val TIMA = 0xFF05.toUShort()
        val TMA = 0xFF06.toUShort()
        val TAC = 0xFF07.toUShort()
        val IF = 0xFF0F.toUShort()
        val LCDC = 0xFF40.toUShort()
        val STAT = 0xFF41.toUShort()
        val LY = 0xFF44.toUShort()
        val DMA = 0xFF46.toUShort()
        val BGP = 0xFF47.toUShort()
        val OBP0 = 0xFF48.toUShort()
        val KEY1 = 0xFF4D.toUShort()
        val IE = 0xFFFF.toUShort()
    }
}
