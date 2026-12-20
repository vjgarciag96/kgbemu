package com.vicgarci.kgbem.ppu

/**
 * One completed LCD frame of [WIDTH] x [HEIGHT] pixels, each a DMG shade from 0 (white) to 3
 * (black). Its contents never change after it is delivered.
 */
class Frame internal constructor(
    private val shades: ByteArray,
) {

    fun shadeAt(x: Int, y: Int): Int = shades[y * WIDTH + x].toInt()

    companion object {
        const val WIDTH = 160
        const val HEIGHT = 144
    }
}
