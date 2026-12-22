package com.vicgarci.kgbem.cpu

/** How long a transfer runs, after the instruction that started it. */
internal const val DMA_T_CYCLES = 640

/** The cycles of `LDH (0xFF46),A`, which arrive in one tick after its write. */
internal const val WRITING_INSTRUCTION_T_CYCLES = 12

/** One transfer's worth of bytes, all different: 0x01 to 0xA0. */
internal val DMA_BYTES: List<UByte> = (0x01..0xA0).map { it.toUByte() }

/** Writes [DMA_BYTES] into a memory or ROM image, from [start]. */
internal fun ByteArray.writeDmaBytes(start: Int) {
    DMA_BYTES.forEachIndexed { index, value -> this[start + index] = value.toByte() }
}
