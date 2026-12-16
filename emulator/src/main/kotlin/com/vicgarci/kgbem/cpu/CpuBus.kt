package com.vicgarci.kgbem.cpu

/**
 * The CPU's view of the system: the memory map, the time-driven devices behind it, and the
 * interrupt registers IF (0xFF0F) and IE (0xFFFF).
 */
interface CpuBus {

    fun readByte(address: UShort): UByte

    fun writeByte(address: UShort, value: UByte)

    /**
     * Advances the time-driven devices behind the bus by [tCycles].
     */
    fun tick(tCycles: Int)

    /**
     * The interrupts that are both enabled (IE) and requested (IF).
     *
     * The bits of IE and IF correspond to the following interrupts:
     * - Bit 0: V-Blank Interrupt
     * - Bit 1: LCD STAT Interrupt
     * - Bit 2: Timer Interrupt
     * - Bit 3: Serial Interrupt
     * - Bit 4: Joypad Interrupt
     */
    val interruptPendingMask: UByte
        get() = readByte(INTERRUPT_ENABLE) and readByte(INTERRUPT_FLAGS) and 0x1F.toUByte()

    fun anyInterruptPending(): Boolean {
        return interruptPendingMask != 0b0.toUByte()
    }

    fun setInterruptFlagBit(bitPosition: Int, value: Boolean) {
        setBit(INTERRUPT_FLAGS, bitPosition, value)
    }

    fun setInterruptEnableBit(bitPosition: Int, value: Boolean) {
        setBit(INTERRUPT_ENABLE, bitPosition, value)
    }

    private fun setBit(address: UShort, bitPosition: Int, value: Boolean) {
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
        val INTERRUPT_FLAGS = 0xFF0F.toUShort()
        val INTERRUPT_ENABLE = 0xFFFF.toUShort()
    }
}
