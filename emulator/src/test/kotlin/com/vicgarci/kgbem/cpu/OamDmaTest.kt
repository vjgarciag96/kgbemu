package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.ppu.Oam
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Runs transfers from a flat 64 KB memory. The tick after a write to the register stands for the
 * instruction that wrote it, as the CPU ticks once at the end of each instruction.
 */
class OamDmaTest {

    private val memory = ByteArray(0x10000)
    private val oam = Oam()
    private val oamDma = OamDma(oam, readSource = { address -> memory[address].toUByte() })

    // Source

    @Test
    fun write_copies160BytesFromTheStartOfThePage() {
        memory.writeDmaBytes(0xC100)

        startTransfer(0xC1)
        oamDma.tick(DMA_T_CYCLES)

        assertEquals(DMA_BYTES, (0xFE00..0xFE9F).map { oam.read(it) })
    }

    @Test
    fun pageDF_readsWorkRamAtDF00() = assertReadsFrom(page = 0xDF, source = 0xDF00)

    @Test
    fun pageE0_readsWorkRamAtC000() = assertReadsFrom(page = 0xE0, source = 0xC000)

    @Test
    fun pageFE_readsWorkRamAtDE00() = assertReadsFrom(page = 0xFE, source = 0xDE00)

    @Test
    fun pageFF_readsWorkRamAtDF00() = assertReadsFrom(page = 0xFF, source = 0xDF00)

    // Timing

    @Test
    fun oam_isBlockedFromTheWriteItself() {
        oamDma.write(DMA, 0xC1.toUByte())

        assertEquals(0xFF.toUByte(), oam.read(0xFE00))
    }

    @Test
    fun oam_639TCyclesAfterTheWritingInstruction_isBlocked() {
        startTransfer(0xC1)

        oamDma.tick(DMA_T_CYCLES - 1)

        assertEquals(0xFF.toUByte(), oam.read(0xFE00))
    }

    @Test
    fun oam_640TCyclesAfterTheWritingInstruction_isAccessible() {
        startTransfer(0xC1)
        oamDma.tick(DMA_T_CYCLES - 1)

        oamDma.tick(1)

        assertEquals(0x00.toUByte(), oam.read(0xFE00))
    }

    // Restart

    @Test
    fun secondWrite_blocksOamForAFresh640TCycles() {
        startTransfer(0xC1)
        oamDma.tick(DMA_T_CYCLES - 1)

        startTransfer(0xC2)
        oamDma.tick(DMA_T_CYCLES - 1)

        assertEquals(0xFF.toUByte(), oam.read(0xFE00))
    }

    @Test
    fun secondWrite_leavesTheSecondSourcesBytes() {
        memory.fill(0x55, fromIndex = 0xC100, toIndex = 0xC1A0)
        memory.writeDmaBytes(0xC200)
        startTransfer(0xC1)
        oamDma.tick(DMA_T_CYCLES - 1)

        startTransfer(0xC2)
        oamDma.tick(DMA_T_CYCLES)

        assertEquals(DMA_BYTES, (0xFE00..0xFE9F).map { oam.read(it) })
    }

    // Register

    @Test
    fun register_beforeAnyWrite_readsFF() {
        assertEquals(0xFF.toUByte(), oamDma.read(DMA))
    }

    @Test
    fun register_duringATransfer_readsTheLastValueWritten() {
        startTransfer(0xFE)

        assertEquals(0xFE.toUByte(), oamDma.read(DMA))
    }

    @Test
    fun register_afterATransfer_readsTheLastValueWritten() {
        startTransfer(0xC1)
        oamDma.tick(DMA_T_CYCLES)

        assertEquals(0xC1.toUByte(), oamDma.read(DMA))
    }

    @Test
    fun read_ofAnotherRegister_fails() {
        val error = assertFailsWith<IllegalStateException> { oamDma.read(0xFF45) }

        assertEquals("Not the OAM DMA register: 65349", error.message)
    }

    @Test
    fun write_toAnotherRegister_fails() {
        val error = assertFailsWith<IllegalStateException> { oamDma.write(0xFF47, 0xC1.toUByte()) }

        assertEquals("Not the OAM DMA register: 65351", error.message)
    }

    /** Writes [page] to the register and ends the instruction that did it. */
    private fun startTransfer(page: Int) {
        oamDma.write(DMA, page.toUByte())
        oamDma.tick(WRITING_INSTRUCTION_T_CYCLES)
    }

    private fun assertReadsFrom(page: Int, source: Int) {
        memory[source] = 0x42

        startTransfer(page)
        oamDma.tick(DMA_T_CYCLES)

        assertEquals(0x42.toUByte(), oam.read(0xFE00), "page 0x%02X should read from 0x%04X".format(page, source))
    }

    private companion object {
        const val DMA = 0xFF46
    }
}
