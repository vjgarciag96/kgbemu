package com.vicgarci.kgbem.cpu

/**
 * Plain read/write storage for the [size] bytes of one memory region starting at [start].
 */
internal class Ram(
    private val start: Int,
    size: Int,
) {

    private val bytes = ByteArray(size)

    fun read(address: Int): UByte = bytes[address - start].toUByte()

    fun write(address: Int, value: UByte) {
        bytes[address - start] = value.toByte()
    }
}
