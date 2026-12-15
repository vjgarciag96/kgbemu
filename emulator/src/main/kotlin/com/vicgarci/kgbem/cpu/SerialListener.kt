package com.vicgarci.kgbem.cpu

/**
 * Receives each byte the program sends through the serial port.
 */
fun interface SerialListener {
    fun onByteTransferred(byte: UByte)
}
