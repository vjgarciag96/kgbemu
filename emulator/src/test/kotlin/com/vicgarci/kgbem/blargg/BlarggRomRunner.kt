package com.vicgarci.kgbem.blargg

import com.vicgarci.kgbem.cpu.CPU
import com.vicgarci.kgbem.cpu.MemoryBus

/**
 * Runs one of Blargg's test ROMs on a post-boot CPU and collects what it prints to the serial
 * port, until the ROM reports "Passed" or "Failed" or [stepLimit] is reached.
 */
class BlarggRomRunner(
    private val stepLimit: Long = STEP_LIMIT,
) {

    fun run(rom: ByteArray): RunResult {
        val output = StringBuilder()
        val memory = Array(0x10000) { 0.toUByte() }
        // No PPU yet: LY always reads the first V-Blank line, so the ROM's waits for V-Blank end
        // at once instead of timing out.
        memory[LY] = 0x90.toUByte()
        val memoryBus = MemoryBus(memory) { byte -> output.append(byte.toInt().toChar()) }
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
        } catch (e: IllegalStateException) {
            // The CPU rejects opcodes it cannot decode; report it with the output so far.
            return RunResult(output.toString(), stepLimitHit = false, cpuError = e.message)
        }
        return RunResult(output.toString(), stepLimitHit = steps >= stepLimit)
    }

    data class RunResult(
        val output: String,
        val stepLimitHit: Boolean,
        val cpuError: String? = null,
    ) {
        val passed: Boolean
            get() = output.contains(PASSED)
    }

    private companion object {
        // The slowest ROM, 11-op a,(hl), reports after about 7.4 million steps.
        const val STEP_LIMIT = 20_000_000L
        const val FAILURE_DETAILS_STEPS = 1_000_000
        const val LY = 0xFF44
        const val PASSED = "Passed"
        const val FAILED = "Failed"
    }
}
