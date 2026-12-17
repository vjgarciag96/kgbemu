package com.vicgarci.kgbem.cpu

class StackPointer(
    private var value: UShort,
) {

    /**
     * Return the current program counter.
     */
    fun get(): UShort {
        return value
    }

    /**
     * Return the current stack pointer and increase it by one.
     */
    fun getAndIncrement(): UShort {
        val currValue = value
        value = (value.toInt() + 1).toUShort()
        return currValue
    }

    /**
     * Decrease the stack pointer by one and return its value.
     */
    fun decrementAndGet(): UShort {
        value = (value.toInt() - 1).toUShort()
        return value
    }

    /**
     * Set the stack pointer to the given [address].
     */
    fun setTo(address: UShort) {
        value = address
    }

    companion object {

        /**
         * Stack pointer in the DMG post-boot state: at 0xFFFE, the top of high RAM.
         */
        fun postBoot(): StackPointer {
            return StackPointer(0xFFFE.toUShort())
        }
    }
}
