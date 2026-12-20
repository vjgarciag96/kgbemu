package com.vicgarci.kgbem.ppu

/**
 * Receives each frame the PPU completes, at the start of V-Blank (line 144).
 */
fun interface FrameListener {
    fun onFrame(frame: Frame)
}
