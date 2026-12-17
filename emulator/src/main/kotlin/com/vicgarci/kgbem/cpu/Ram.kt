package com.vicgarci.kgbem.cpu

/**
 * Plain read/write storage for one memory region, one byte per address in [addresses].
 */
internal class Ram(
    addresses: IntRange,
) {

    private val start = addresses.first
    private val bytes = ByteArray(addresses.count())

    fun read(address: Int): UByte = bytes[address - start].toUByte()

    fun write(address: Int, value: UByte) {
        bytes[address - start] = value.toByte()
    }
}
