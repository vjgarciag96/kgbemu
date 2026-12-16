package com.vicgarci.kgbem.mooneye

import com.vicgarci.kgbem.cpu.CPU
import com.vicgarci.kgbem.cpu.MemoryBus
import com.vicgarci.kgbem.cpu.ProgramCounter
import com.vicgarci.kgbem.cpu.Registers
import com.vicgarci.kgbem.cpu.StackPointer

/**
 * Runs one of Mooneye's test ROMs on a post-boot CPU until it executes `LD B,B` (opcode 0x40),
 * the suite's "test finished" marker, or [stepLimit] is reached. A ROM passes when B, C, D, E, H
 * and L then hold the Fibonacci numbers 3, 5, 8, 13, 21, 34.
 */
class MooneyeRomRunner(
    private val stepLimit: Long = STEP_LIMIT,
) {

    fun run(rom: ByteArray): RunResult {
        val memoryBus = MemoryBus()
        memoryBus.loadRom(rom)
        val registers = Registers.postBoot()
        val programCounter = ProgramCounter.postBoot()
        val cpu = CPU(registers, programCounter, memoryBus, StackPointer(0xFFFE.toUShort()))

        var steps = 0L
        try {
            while (steps < stepLimit) {
                val address = programCounter.get()
                val opcode = memoryBus.readByte(address)
                cpu.step()
                steps++
                // A halted CPU or an interrupt dispatch leaves PC elsewhere: LD B,B did not run.
                val executedLdBB = opcode == LD_B_B &&
                    programCounter.get() == (address + 1u).toUShort()
                if (executedLdBB) {
                    val result = with(registers) { listOf(b, c, d, e, h, l) }
                    return RunResult(result, stepLimitHit = false, steps = steps)
                }
            }
        } catch (e: IllegalStateException) {
            // The CPU rejects opcodes it cannot decode.
            return RunResult(registers = null, stepLimitHit = false, steps = steps, cpuError = e.message)
        }
        return RunResult(registers = null, stepLimitHit = true, steps = steps)
    }

    /**
     * @property registers B, C, D, E, H and L once `LD B,B` executed, else null.
     */
    data class RunResult(
        val registers: List<UByte>?,
        val stepLimitHit: Boolean,
        val steps: Long,
        val cpuError: String? = null,
    ) {
        val passed: Boolean
            get() = registers == PASS_REGISTERS
    }

    companion object {
        /** The slowest ROM, bits_ramg, finishes after about 3.5 million steps. */
        const val STEP_LIMIT = 10_000_000L
        private val LD_B_B = 0x40.toUByte()
        private val PASS_REGISTERS = listOf(3, 5, 8, 13, 21, 34).map { it.toUByte() }
    }
}
