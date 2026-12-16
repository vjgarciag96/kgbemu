package com.vicgarci.kgbem.cpu

class MemoryBus(
    private val memory: Array<UByte> = Array(0x10000) { 0b0.toUByte() },
    private val serialListener: SerialListener? = null,
) {

    private var romLoaded = false
    private val timer = Timer(requestInterrupt = { setInterruptFlagBit(TIMER_INTERRUPT, true) })

    /**
     * Get the interrupt pending mask, which indicates which interrupts are both
     * enabled and requested.
     */
    val interruptPendingMask: UByte
        get() = interruptEnable and interruptFlags and 0x1F.toUByte()

    /**
     * Get the interrupt flags register (IF, located at address 0xFF0F). This register
     * indicates which interrupts are requested.
     *
     * The bits in this register correspond to the following interrupts:
     * - Bit 0: V-Blank Interrupt
     * - Bit 1: LCD STAT Interrupt
     * - Bit 2: Timer Interrupt
     * - Bit 3: Serial Interrupt
     * - Bit 4: Joypad Interrupt
     * - Bit 5-7: Unused (always read as 0)
     */
    private val interruptFlags: UByte
        get() = memory[0xFF0F]

    /**
     * Get the interrupt enable register (IE, located at address 0xFFFF). This register
     * enables or disables the individual interrupt sources.
     */
    private val interruptEnable: UByte
        get() = memory[0xFFFF]

    fun readByte(address: UShort): UByte {
        val index = address.toInt()
        if (index in Timer.ADDRESSES) return timer.read(address)
        return memory[index]
    }

    fun writeByte(address: UShort, value: UByte) {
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
    fun tick(tCycles: Int) {
        timer.tick(tCycles)
    }

    fun anyInterruptPending(): Boolean {
        return interruptPendingMask != 0b0.toUByte()
    }

    fun setInterruptFlagBit(bitPosition: Int, value: Boolean) {
        setBit(0xFF0F.toUShort(), bitPosition, value)
    }

    fun setInterruptEnableBit(bitPosition: Int, value: Boolean) {
        setBit(0xFFFF.toUShort(), bitPosition, value)
    }

    private fun MemoryBus.setBit(address: UShort, bitPosition: Int, value: Boolean) {
        val currentValue = readByte(address).toInt()
        val mask = 1 shl bitPosition
        val newValue = if (value) {
            currentValue or mask
        } else {
            currentValue and mask.inv()
        }
        writeByte(address, newValue.toUByte())
    }

    private companion object {
        const val ROM_END = 0x7FFF
        const val TIMER_INTERRUPT = 2
        const val SERIAL_DATA = 0xFF01
        const val SERIAL_CONTROL = 0xFF02
        val SERIAL_TRANSFER_START = 0x81.toUByte()
    }
}
