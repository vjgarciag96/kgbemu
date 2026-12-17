package com.vicgarci.kgbem

/**
 * Reads the ROM at [resourcePath] from the test resources, failing with the path if it is missing.
 */
fun loadTestRom(resourcePath: String): ByteArray {
    val stream = object {}.javaClass.getResourceAsStream(resourcePath)
        ?: error("Missing test ROM $resourcePath")
    return stream.use { it.readBytes() }
}
