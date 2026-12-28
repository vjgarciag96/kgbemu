package com.vicgarci.kgbem.cartridge

import kotlin.test.Test
import kotlin.test.assertEquals

class RealTimeClockTest {

    private val clock = RealTimeClock()

    @Test
    fun oneCycleShortOfASecond_doesNotCount() {
        clock.tick(CYCLES_PER_SECOND - 1)

        assertEquals(listOf(0, 0, 0, 0, 0), clock.latchedRegisters())
    }

    @Test
    fun cyclesAddUpToASecond() {
        clock.tick(CYCLES_PER_SECOND - 1)
        clock.tick(1)

        assertEquals(listOf(1, 0, 0, 0, 0), clock.latchedRegisters())
    }

    @Test
    fun lastSecondOfDay_carriesIntoEveryRegister() {
        clock.set(59, 59, 23, 4, 0x00)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(0, 0, 0, 5, 0x00), clock.latchedRegisters())
    }

    @Test
    fun day255_carriesIntoDayHighBit() {
        clock.set(59, 59, 23, 0xFF, 0x00)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(0, 0, 0, 0, 0x01), clock.latchedRegisters())
    }

    @Test
    fun day511_wrapsToZeroAndSetsCarryFlag() {
        clock.set(59, 59, 23, 0xFF, 0x01)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(0, 0, 0, 0, 0x80), clock.latchedRegisters())
    }

    @Test
    fun carryFlag_staysSetOnLaterDays() {
        clock.set(59, 59, 23, 0x01, 0x80)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(0, 0, 0, 2, 0x80), clock.latchedRegisters())
    }

    @Test
    fun haltFlag_stopsTheClock() {
        clock.set(10, 0, 0, 0, 0x40)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(10, 0, 0, 0, 0x40), clock.latchedRegisters())
    }

    @Test
    fun secondsWrite_restartsTheCurrentSecond() {
        clock.tick(CYCLES_PER_SECOND - 1)
        clock.write(0, 10u)

        clock.tick(1)

        assertEquals(10, clock.latchedRegisters().first())
    }

    @Test
    fun outOfRangeSeconds_wrapWithoutCarryingIntoMinutes() {
        clock.set(63, 0, 0, 0, 0x00)

        clock.tick(CYCLES_PER_SECOND)

        assertEquals(listOf(0, 0, 0, 0, 0), clock.latchedRegisters())
    }

    @Test
    fun writes_keepOnlyTheBitsEachRegisterHas() {
        clock.set(0xFF, 0xFF, 0xFF, 0xFF, 0xFF)

        assertEquals(listOf(0x3F, 0x3F, 0x1F, 0xFF, 0xC1), clock.latchedRegisters())
    }

    @Test
    fun registerPastTheLast_readsFF() {
        assertEquals(0xFF.toUByte(), clock.read(5))
    }

    private fun RealTimeClock.set(vararg registers: Int) {
        registers.forEachIndexed { index, value -> write(index, value.toUByte()) }
    }

    private fun RealTimeClock.latchedRegisters(): List<Int> {
        latch()
        return (0..4).map { read(it).toInt() }
    }

    private companion object {
        const val CYCLES_PER_SECOND = 4_194_304
    }
}
