package com.vicgarci.kgbem.cpu

/**
 * The I/O registers at 0xFF00-0xFF7F. The [timer] serves 0xFF04-0xFF07, a write starting a
 * serial transfer delivers SB to [serialListener], LY always reads the first V-Blank line, and
 * the CGB-only KEY1 reads 0xFF as on a DMG. Every other register, IF included, is plain storage.
 */
internal class IoRegisters(
    private val serialListener: SerialListener?,
    private val timer: Timer,
) {

    private val registers = Ram(ADDRESSES)

    fun read(address: Int): UByte {
        return when (address) {
            in Timer.ADDRESSES -> timer.read(address.toUShort())
            // No PPU yet: LY reads the first V-Blank line, so waits for V-Blank end at once.
            LY -> LY_FIRST_V_BLANK_LINE
            // Software tells a DMG from a CGB by KEY1 reading 0xFF (no speed switch).
            KEY1 -> UNMAPPED
            else -> registers.read(address)
        }
    }

    fun write(address: Int, value: UByte) {
        when (address) {
            in Timer.ADDRESSES -> timer.write(address.toUShort(), value)
            LY -> Unit
            SERIAL_CONTROL -> writeSerialControl(value)
            else -> registers.write(address, value)
        }
    }

    fun tick(tCycles: Int) {
        timer.tick(tCycles)
    }

    private fun writeSerialControl(value: UByte) {
        if (value != SERIAL_TRANSFER_START) {
            registers.write(SERIAL_CONTROL, value)
            return
        }
        serialListener?.onByteTransferred(registers.read(SERIAL_DATA))
        // The transfer completes instantly, clearing the transfer start bit.
        registers.write(SERIAL_CONTROL, (value.toInt() and 0x7F).toUByte())
    }

    companion object {
        val ADDRESSES = 0xFF00..0xFF7F
        private const val SERIAL_DATA = 0xFF01
        private const val SERIAL_CONTROL = 0xFF02
        private const val LY = 0xFF44
        private const val KEY1 = 0xFF4D
        private val SERIAL_TRANSFER_START = 0x81.toUByte()
        private val LY_FIRST_V_BLANK_LINE = 0x90.toUByte()
        private val UNMAPPED = 0xFF.toUByte()
    }
}
