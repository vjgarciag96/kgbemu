package com.vicgarci.kgbem.screenshot

import com.vicgarci.kgbem.ppu.Frame
import com.vicgarci.kgbem.ppu.FrameListener

/**
 * Counts the frames the PPU delivers and keeps the last one.
 */
class FrameCollector : FrameListener {

    var lastFrame: Frame? = null
        private set
    var count = 0
        private set

    override fun onFrame(frame: Frame) {
        lastFrame = frame
        count++
    }
}
