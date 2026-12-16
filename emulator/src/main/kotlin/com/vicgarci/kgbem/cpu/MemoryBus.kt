package com.vicgarci.kgbem.cpu

class MemoryBus(
    private val memory: Array<UByte> = Array(0x10000) { 0b0.toUByte() },
    private val serialListener: SerialListener? = null,
) : CpuBus {

    private var romLoaded = false
    private val timer = Timer(requestInterrupt = { setInterruptFlagBit(Timer.INTERRUPT_BIT, true) })

    override fun readByte(address: UShort): UByte {
        val index = address.toInt()
        if (index in Timer.ADDRESSES) return timer.read(address)
        return memory[index]
    }

    override fun writeByte(address: UShort, value: UByte) {
        val index = address.toInt()
        // Cartridge ROM is read-only; writes there target MBC registers, which are not modelled.
        if (romLoaded && index <= ROM_END) return
        if (index in Timer.ADDRESSES) {
            timer.write(address, value)
            return
        }
        if (index == SERIAL_CONTROL && value == SERIAL_TRANSFER_START) {
            serialListener?.onByteTransferred(memory[SERIAL_DATA])
            // The transfer completes instantly, clearing the transfer start bit.
            memory[index] = (value.toInt() and 0x7F).toUByte()
            return
        }
        memory[index] = value
    }

    /**
     * Copy [rom] to the start of the address space and make 0x0000-0x7FFF read-only.
     * Only 32KB ROMs without memory bank controller are supported.
     */
    fun loadRom(rom: ByteArray) {
        require(rom.size <= ROM_END + 1) { "ROM of ${rom.size} bytes does not fit in 32KB" }
        rom.forEachIndexed { index, byte -> memory[index] = byte.toUByte() }
        romLoaded = true
    }

    /**
     * Advances the time-driven devices behind the bus by [tCycles].
     */
    override fun tick(tCycles: Int) {
        timer.tick(tCycles)
    }

    private companion object {
        const val ROM_END = 0x7FFF
        const val SERIAL_DATA = 0xFF01
        const val SERIAL_CONTROL = 0xFF02
        val SERIAL_TRANSFER_START = 0x81.toUByte()
    }
}
