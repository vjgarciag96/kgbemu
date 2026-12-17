package com.vicgarci.kgbem.cpu

/**
 * The DMG timer: DIV (0xFF04), TIMA (0xFF05), TMA (0xFF06) and TAC (0xFF07), advanced in
 * T-cycles by [tick]. Calls [requestInterrupt] each time TIMA overflows.
 */
class Timer(
    private val requestInterrupt: () -> Unit,
) {

    /** 16-bit internal counter advanced once per T-cycle; DIV is its upper byte. */
    private var counter = 0
    private var tima = 0
    private var tma = 0
    private var tac = 0

    fun tick(tCycles: Int) {
        val end = counter + tCycles
        if (tac and TAC_ENABLE != 0) {
            val period = TIMA_PERIODS[tac and TAC_CLOCK_SELECT]
            // Periods divide 0x10000, so counting on the unwrapped value keeps the phase.
            repeat(end / period - counter / period) { incrementTima() }
        }
        counter = end and 0xFFFF
    }

    fun read(address: UShort): UByte {
        val value = when (address.toInt()) {
            DIV -> counter ushr 8
            TIMA -> tima
            TMA -> tma
            TAC -> TAC_UNUSED_BITS or tac
            else -> error("Not a timer register: $address")
        }
        return value.toUByte()
    }

    fun write(address: UShort, value: UByte) {
        when (address.toInt()) {
            DIV -> counter = 0
            TIMA -> tima = value.toInt()
            TMA -> tma = value.toInt()
            TAC -> tac = value.toInt() and TAC_WRITABLE_BITS
            else -> error("Not a timer register: $address")
        }
    }

    private fun incrementTima() {
        if (tima == 0xFF) {
            tima = tma
            requestInterrupt()
        } else {
            tima++
        }
    }

    companion object {
        /** Bit of IF and IE that the timer interrupt uses. */
        const val INTERRUPT_BIT = 2

        val ADDRESSES: IntRange = 0xFF04..0xFF07

        private const val DIV = 0xFF04
        private const val TIMA = 0xFF05
        private const val TMA = 0xFF06
        private const val TAC = 0xFF07

        private const val TAC_ENABLE = 0x04
        private const val TAC_CLOCK_SELECT = 0x03
        private const val TAC_WRITABLE_BITS = 0x07
        private const val TAC_UNUSED_BITS = 0xF8

        /** T-cycles per TIMA increment, indexed by TAC's clock select bits. */
        private val TIMA_PERIODS = intArrayOf(1024, 16, 64, 256)
    }
}
