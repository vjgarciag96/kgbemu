package com.vicgarci.kgbem.blargg

import com.vicgarci.kgbem.cpu.CPU
import com.vicgarci.kgbem.cpu.MemoryBus
import com.vicgarci.kgbem.ppu.Frame
import com.vicgarci.kgbem.ppu.FrameListener

/**
 * Runs one of Blargg's test ROMs on a post-boot CPU and collects what it prints to the serial
 * port, until the ROM reports "Passed" or "Failed" or [stepLimit] is reached.
 *
 * With [framesAfterPassed] above 0, a ROM that passed runs on until the PPU has delivered that
 * many more frames (still within [stepLimit]), and the last frame is returned.
 */
class BlarggRomRunner(
    private val stepLimit: Long = STEP_LIMIT,
    private val framesAfterPassed: Int = 0,
) {

    fun run(rom: ByteArray): RunResult {
        val output = StringBuilder()
        var lastFrame: Frame? = null
        var framesDelivered = 0
        // Without frames to wait for, no listener: the PPU then skips copying each frame.
        val frameListener = if (framesAfterPassed > 0) {
            FrameListener { frame ->
                lastFrame = frame
                framesDelivered++
            }
        } else {
            null
        }
        val memoryBus = MemoryBus(
            serialListener = { byte -> output.append(byte.toInt().toChar()) },
            frameListener = frameListener,
        )
        memoryBus.loadRom(rom)
        val cpu = CPU.postBoot(memoryBus)

        var steps = 0L
        var checkedLength = 0
        try {
            while (steps < stepLimit) {
                cpu.step()
                steps++
                if (output.length != checkedLength) {
                    checkedLength = output.length
                    if (output.contains(PASSED)) break
                    if (output.contains(FAILED)) {
                        // Let the ROM finish printing the lines after "Failed" too.
                        repeat(FAILURE_DETAILS_STEPS) { cpu.step() }
                        break
                    }
                }
            }
            if (output.contains(PASSED)) {
                val lastFrameNeeded = framesDelivered + framesAfterPassed
                while (framesDelivered < lastFrameNeeded && steps < stepLimit) {
                    cpu.step()
                    steps++
                }
            }
        } catch (e: IllegalStateException) {
            // The CPU rejects opcodes it cannot decode; report it with the output so far.
            return RunResult(output.toString(), stepLimitHit = false, cpuError = e.message)
        }
        return RunResult(output.toString(), stepLimitHit = steps >= stepLimit, lastFrame = lastFrame)
    }

    /**
     * @property lastFrame the last frame delivered, when the runner waited for frames.
     */
    data class RunResult(
        val output: String,
        val stepLimitHit: Boolean,
        val cpuError: String? = null,
        val lastFrame: Frame? = null,
    ) {
        val passed: Boolean
            get() = output.contains(PASSED)
    }

    companion object {
        /** The slowest individual ROM, 11-op a,(hl), reports after about 7.4 million steps. */
        const val STEP_LIMIT = 20_000_000L
        private const val FAILURE_DETAILS_STEPS = 1_000_000
        private const val PASSED = "Passed"
        private const val FAILED = "Failed"
    }
}
