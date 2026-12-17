package com.vicgarci.kgbem.cpu

/**
 * Enables or disables one interrupt in IE (0xFFFF), leaving the other bits as they are. Tests use
 * it to arrange interrupts; the CPU itself never writes IE.
 */
fun CpuBus.setInterruptEnableBit(bitPosition: Int, value: Boolean) {
    val address = 0xFFFF.toUShort()
    val currentValue = readByte(address).toInt()
    val mask = 1 shl bitPosition
    val newValue = if (value) currentValue or mask else currentValue and mask.inv()
    writeByte(address, newValue.toUByte())
}
