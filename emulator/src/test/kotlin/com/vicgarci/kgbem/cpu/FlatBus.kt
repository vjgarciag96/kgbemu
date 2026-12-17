package com.vicgarci.kgbem.cpu

/**
 * Unmapped 64 KB bus for CPU unit tests: every address is a read/write cell of [memory], except
 * the timer registers, which are served by a real [Timer].
 */
class FlatBus(
    private val memory: Array<UByte>,
) : CpuBus {

    private val timer = Timer(requestInterrupt = { setInterruptFlagBit(Timer.INTERRUPT_BIT, true) })

    override fun readByte(address: UShort): UByte {
        val index = address.toInt()
        if (index in Timer.ADDRESSES) return timer.read(address)
        return memory[index]
    }

    override fun writeByte(address: UShort, value: UByte) {
        val index = address.toInt()
        if (index in Timer.ADDRESSES) {
            timer.write(address, value)
            return
        }
        memory[index] = value
    }

    override fun tick(tCycles: Int) {
        timer.tick(tCycles)
    }
}
