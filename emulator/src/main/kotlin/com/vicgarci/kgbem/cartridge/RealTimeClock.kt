package com.vicgarci.kgbem.cartridge

/**
 * The MBC3's real-time clock: seconds, minutes, hours and a 9-bit day counter. Reads see the
 * values copied by the last [latch]; writes set the running clock.
 *
 * It counts emulated time, so it starts at zero with the cartridge and stops while the emulator
 * is not running.
 */
internal class RealTimeClock {

    private val running = IntArray(REGISTER_COUNT)
    private val latched = IntArray(REGISTER_COUNT)
    private var cyclesIntoSecond = 0

    /** Reads latched register [index]: seconds, minutes, hours, day low, day high and flags. */
    fun read(index: Int): UByte {
        return if (index < REGISTER_COUNT) latched[index].toUByte() else 0xFF.toUByte()
    }

    /** Writes running register [index], keeping only the bits it has. */
    fun write(index: Int, value: UByte) {
        if (index >= REGISTER_COUNT) return
        running[index] = value.toInt() and REGISTER_BITS[index]
        if (index == SECONDS) cyclesIntoSecond = 0
    }

    fun latch() {
        running.copyInto(latched)
    }

    fun tick(tCycles: Int) {
        if (running[DAY_HIGH] and HALT_FLAG != 0) return
        cyclesIntoSecond += tCycles
        while (cyclesIntoSecond >= CYCLES_PER_SECOND) {
            cyclesIntoSecond -= CYCLES_PER_SECOND
            advanceOneSecond()
        }
    }

    private fun advanceOneSecond() {
        if (advance(SECONDS, limit = 60) && advance(MINUTES, limit = 60) &&
            advance(HOURS, limit = 24)
        ) {
            advanceOneDay()
        }
    }

    /**
     * Adds one to register [index] and returns whether it carries. Only reaching [limit] carries:
     * an out-of-range value written by the game counts up to the register's width and wraps.
     */
    private fun advance(index: Int, limit: Int): Boolean {
        val next = running[index] + 1
        running[index] = if (next == limit) 0 else next and REGISTER_BITS[index]
        return next == limit
    }

    private fun advanceOneDay() {
        val next = ((running[DAY_HIGH] and DAY_BIT_8) shl 8 or running[DAY_LOW]) + 1
        val overflow = if (next > MAX_DAY) DAY_CARRY_FLAG else 0
        running[DAY_LOW] = next and 0xFF
        // The carry flag stays set until the game clears it.
        running[DAY_HIGH] =
            (running[DAY_HIGH] and DAY_BIT_8.inv()) or ((next shr 8) and DAY_BIT_8) or overflow
    }

    private companion object {
        const val SECONDS = 0
        const val MINUTES = 1
        const val HOURS = 2
        const val DAY_LOW = 3
        const val DAY_HIGH = 4
        const val REGISTER_COUNT = 5
        const val DAY_BIT_8 = 0x01
        const val HALT_FLAG = 0x40
        const val DAY_CARRY_FLAG = 0x80
        const val MAX_DAY = 0x1FF
        const val CYCLES_PER_SECOND = 4_194_304
        val REGISTER_BITS = intArrayOf(0x3F, 0x3F, 0x1F, 0xFF, 0xC1)
    }
}
