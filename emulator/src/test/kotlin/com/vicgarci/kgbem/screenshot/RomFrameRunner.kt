package com.vicgarci.kgbem.screenshot

import com.vicgarci.kgbem.cpu.CPU
import com.vicgarci.kgbem.cpu.MemoryBus
import com.vicgarci.kgbem.ppu.Frame

/**
 * Runs a ROM on a post-boot CPU until the PPU has delivered [frames] frames. For ROMs that report
 * nothing but their picture, which takes a few frames to load.
 */
class RomFrameRunner(
    private val frames: Int = 10,
    private val stepLimit: Long = STEP_LIMIT,
) {

    /** Returns the last of the frames, or fails if they have not all arrived after [stepLimit] steps. */
    fun run(rom: ByteArray): Frame {
        val delivered = FrameCollector()
        val memoryBus = MemoryBus(frameListener = delivered)
        memoryBus.loadRom(rom)
        val cpu = CPU.postBoot(memoryBus)

        var steps = 0L
        while (delivered.count < frames) {
            check(steps < stepLimit) { "Only ${delivered.count} of $frames frames after $stepLimit steps" }
            cpu.step()
            steps++
        }
        return checkNotNull(delivered.lastFrame)
    }

    private companion object {
        /** Ten frames take at most 175 560 steps, as the shortest step is 4 T-cycles, plus any time with the LCD off. */
        const val STEP_LIMIT = 1_000_000L
    }
}
