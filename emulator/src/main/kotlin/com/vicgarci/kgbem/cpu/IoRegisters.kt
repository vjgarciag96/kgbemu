package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.ppu.Ppu

/**
 * The I/O registers at 0xFF00-0xFF7F. The [joypad], the [timer], the [ppu] and [oamDma] serve their
 * own registers, a write starting a serial transfer delivers SB to [serialListener], and the CGB-only KEY1 reads
 * 0xFF as on a DMG. Every other register, IF included, is plain storage.
 */
internal class IoRegisters(
    private val serialListener: SerialListener?,
    private val joypad: Joypad,
    private val timer: Timer,
    private val ppu: Ppu,
    private val oamDma: OamDma,
) {

    private val registers = Ram(ADDRESSES)

    fun read(address: Int): UByte {
        return when (address) {
            in Joypad.ADDRESSES -> joypad.read(address)
            in Timer.ADDRESSES -> timer.read(address.toUShort())
            in Ppu.ADDRESSES -> ppu.read(address)
            in OamDma.ADDRESSES -> oamDma.read(address)
            // Software tells a DMG from a CGB by KEY1 reading 0xFF (no speed switch).
            KEY1 -> UNMAPPED
            else -> registers.read(address)
        }
    }

    fun write(address: Int, value: UByte) {
        when (address) {
            in Joypad.ADDRESSES -> joypad.write(address, value)
            in Timer.ADDRESSES -> timer.write(address.toUShort(), value)
            in Ppu.ADDRESSES -> ppu.write(address, value)
            in OamDma.ADDRESSES -> oamDma.write(address, value)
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
        private const val KEY1 = 0xFF4D
        private val SERIAL_TRANSFER_START = 0x81.toUByte()
        private val UNMAPPED = 0xFF.toUByte()
    }
}
