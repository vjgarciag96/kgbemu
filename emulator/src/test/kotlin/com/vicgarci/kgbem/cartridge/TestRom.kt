package com.vicgarci.kgbem.cartridge

/**
 * Builds well-formed ROM images for tests.
 */
object TestRom {

    /**
     * A ROM of the size [romSizeCode] declares, with header bytes 0x0147-0x0149 set to [type],
     * [romSizeCode] and [ramSizeCode], and each 16 KB bank filled with its own bank number
     * (truncated to a byte).
     */
    fun build(type: Int = 0x01, romSizeCode: Int = 0x00, ramSizeCode: Int = 0x00): ByteArray {
        val rom = ByteArray(0x8000 shl romSizeCode) { index -> (index / 0x4000).toByte() }
        rom[0x0147] = type.toByte()
        rom[0x0148] = romSizeCode.toByte()
        rom[0x0149] = ramSizeCode.toByte()
        return rom
    }

    /** A ROM that runs [program], given as opcodes and operands, from the entry point 0x0100. */
    fun withProgram(program: List<Int>): ByteArray {
        val rom = build()
        program.forEachIndexed { index, byte -> rom[0x0100 + index] = byte.toByte() }
        return rom
    }
}
