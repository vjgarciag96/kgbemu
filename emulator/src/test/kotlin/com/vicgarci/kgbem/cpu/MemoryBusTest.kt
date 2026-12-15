package com.vicgarci.kgbem.cpu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
    fun loadRom_copiesRomFromAddressZero() {
        memoryBus.loadRom(byteArrayOf(0x31, 0xFE.toByte()))

        assertEquals(
            listOf(0x31, 0xFE).map { it.toUByte() },
            listOf(memoryBus.readByte(0x0000.toUShort()), memoryBus.readByte(0x0001.toUShort())),
        )
    }

    @Test
    fun loadRom_ignoresLaterWritesToRomArea() {
        memoryBus.loadRom(ByteArray(0x8000) { 0x12 })

        memoryBus.writeByte(0x2000.toUShort(), 0x01.toUByte())

        assertEquals(0x12.toUByte(), memoryBus.readByte(0x2000.toUShort()))
    }

    @Test
    fun loadRom_ignoresWriteToLastRomAddress() {
        memoryBus.loadRom(ByteArray(0x8000) { 0x12 })

        memoryBus.writeByte(0x7FFF.toUShort(), 0x01.toUByte())

        assertEquals(0x12.toUByte(), memoryBus.readByte(0x7FFF.toUShort()))
    }

    @Test
    fun loadRom_keepsWritesOutsideRomArea() {
        memoryBus.loadRom(ByteArray(0x8000))

        memoryBus.writeByte(0x8000.toUShort(), 0x01.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(0x8000.toUShort()))
    }

    @Test
    fun withoutRom_writesToRomAreaAreStored() {
        memoryBus.writeByte(0x2000.toUShort(), 0x01.toUByte())

        assertEquals(0x01.toUByte(), memoryBus.readByte(0x2000.toUShort()))
    }

    @Test
    fun loadRom_rejectsRomLargerThan32KB() {
        assertFailsWith<IllegalArgumentException> {
            memoryBus.loadRom(ByteArray(0x8001))
        }
    }

    private companion object {
        val SB = 0xFF01.toUShort()
        val SC = 0xFF02.toUShort()
    }
}
