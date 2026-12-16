package com.vicgarci.kgbem.cpu

import kotlin.test.Test
import kotlin.test.assertEquals

class TimerTest {

    private var interruptRequests = 0
    private val timer = Timer(requestInterrupt = { interruptRequests++ })

    @Test
    fun div_before256TCycles_readsZero() {
        timer.tick(255)

        assertEquals(0x00.toUByte(), timer.read(DIV))
    }

    @Test
    fun div_after256TCycles_readsOne() {
        timer.tick(256)

        assertEquals(0x01.toUByte(), timer.read(DIV))
    }

    @Test
    fun divWrite_resetsDivToZero() {
        timer.tick(1000)

        timer.write(DIV, 0x55.toUByte())

        assertEquals(0x00.toUByte(), timer.read(DIV))
    }

    @Test
    fun divWrite_restartsTimaPeriod() {
        timer.write(TAC, 0x05.toUByte())
        timer.tick(10)
        timer.write(DIV, 0x00.toUByte())

        timer.tick(10)

        assertEquals(0x00.toUByte(), timer.read(TIMA), "TIMA after 10 + 10 T-cycles split by a DIV reset")
    }

    @Test
    fun tima_withTac05_doesNotIncrementBefore16TCycles() {
        timer.write(TAC, 0x05.toUByte())

        timer.tick(15)

        assertEquals(0x00.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac05_incrementsEvery16TCycles() {
        timer.write(TAC, 0x05.toUByte())

        timer.tick(16)

        assertEquals(0x01.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac05_appliesEveryIncrementWithinOneTick() {
        timer.write(TAC, 0x05.toUByte())

        timer.tick(32)

        assertEquals(0x02.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac06_doesNotIncrementBefore64TCycles() {
        timer.write(TAC, 0x06.toUByte())

        timer.tick(63)

        assertEquals(0x00.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac06_incrementsEvery64TCycles() {
        timer.write(TAC, 0x06.toUByte())

        timer.tick(64)

        assertEquals(0x01.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac07_doesNotIncrementBefore256TCycles() {
        timer.write(TAC, 0x07.toUByte())

        timer.tick(255)

        assertEquals(0x00.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac07_incrementsEvery256TCycles() {
        timer.write(TAC, 0x07.toUByte())

        timer.tick(256)

        assertEquals(0x01.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac04_doesNotIncrementBefore1024TCycles() {
        timer.write(TAC, 0x04.toUByte())

        timer.tick(1023)

        assertEquals(0x00.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTac04_incrementsEvery1024TCycles() {
        timer.write(TAC, 0x04.toUByte())

        timer.tick(1024)

        assertEquals(0x01.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_withTacEnableBitClear_staysPut() {
        timer.write(TAC, 0x01.toUByte())

        timer.tick(1024)

        assertEquals(0x00.toUByte(), timer.read(TIMA))
    }

    @Test
    fun tima_whenInternalCounterWraps_keepsIncrementing() {
        timer.tick(0xFFFA)
        timer.write(TAC, 0x05.toUByte())

        timer.tick(16)

        assertEquals(0x01.toUByte(), timer.read(TIMA), "TIMA after crossing 0x10000 with TAC 0x05")
    }

    @Test
    fun timaOverflow_reloadsFromTma() {
        timer.write(TIMA, 0xFF.toUByte())
        timer.write(TMA, 0xAB.toUByte())
        timer.write(TAC, 0x05.toUByte())

        timer.tick(16)

        assertEquals(0xAB.toUByte(), timer.read(TIMA))
    }

    @Test
    fun timaOverflow_requestsInterruptOnce() {
        timer.write(TIMA, 0xFF.toUByte())
        timer.write(TMA, 0xAB.toUByte())
        timer.write(TAC, 0x05.toUByte())

        timer.tick(16)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun timaIncrementWithoutOverflow_requestsNoInterrupt() {
        timer.write(TIMA, 0xFE.toUByte())
        timer.write(TAC, 0x05.toUByte())

        timer.tick(16)

        assertEquals(0, interruptRequests)
    }

    @Test
    fun timaOverflowingTwiceWithinOneTick_requestsTwoInterrupts() {
        timer.write(TIMA, 0xFF.toUByte())
        timer.write(TMA, 0xFF.toUByte())
        timer.write(TAC, 0x05.toUByte())

        timer.tick(32)

        assertEquals(2, interruptRequests)
    }

    @Test
    fun tma_readsBackWrittenValue() {
        timer.write(TMA, 0x42.toUByte())

        assertEquals(0x42.toUByte(), timer.read(TMA))
    }

    @Test
    fun tac_readsUnusedUpperBitsAsOne() {
        timer.write(TAC, 0x05.toUByte())

        assertEquals(0xFD.toUByte(), timer.read(TAC))
    }

    private companion object {
        val DIV = 0xFF04.toUShort()
        val TIMA = 0xFF05.toUShort()
        val TMA = 0xFF06.toUShort()
        val TAC = 0xFF07.toUShort()
    }
}
