package com.vicgarci.kgbem.mooneye

import com.vicgarci.kgbem.cartridge.TestRom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MooneyeRomRunnerTest {

    @Test
    fun run_withFibonacciRegistersAtLdBB_passes() {
        val rom = romWithProgram(loadRegisters(3, 5, 8, 13, 21, 34) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertTrue(result.passed, "run should pass: $result")
    }

    @Test
    fun run_reportsRegistersWhenLdBBExecutes() {
        val rom = romWithProgram(loadRegisters(3, 5, 8, 13, 21, 34) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertEquals(listOf(3, 5, 8, 13, 21, 34).map { it.toUByte() }, result.registers)
    }

    @Test
    fun run_withFailureRegistersAtLdBB_fails() {
        val rom = romWithProgram(loadRegisters(0x42, 0x42, 0x42, 0x42, 0x42, 0x42) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertFalse(result.passed, "run should fail: $result")
    }

    @Test
    fun run_withOneRegisterOff_fails() {
        val rom = romWithProgram(loadRegisters(3, 5, 8, 13, 21, 35) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertFalse(result.passed, "run should fail: $result")
    }

    @Test
    fun run_haltedBeforeLdBB_doesNotPass() {
        val rom = romWithProgram(DI + loadRegisters(3, 5, 8, 13, 21, 34) + HALT + LD_B_B)

        val result = MooneyeRomRunner(stepLimit = 1_000).run(rom)

        assertFalse(result.passed, "LD B,B after a HALT that never wakes never runs: $result")
    }

    @Test
    fun run_withoutLdBB_hitsStepLimit() {
        val rom = romWithProgram(JR_TO_SELF)

        val result = MooneyeRomRunner(stepLimit = 1_000).run(rom)

        assertEquals(
            MooneyeRomRunner.RunResult(registers = null, stepLimitHit = true, steps = 1_000),
            result,
        )
    }

    @Test
    fun run_withUndecodableOpcode_reportsCpuError() {
        val rom = romWithProgram(byteArrayOf(0xD3.toByte()))

        val result = MooneyeRomRunner().run(rom)

        assertNotNull(result.cpuError, "run should report the CPU error: $result")
    }

    @Test
    fun run_withUndecodableOpcode_fails() {
        val rom = romWithProgram(byteArrayOf(0xD3.toByte()))

        val result = MooneyeRomRunner().run(rom)

        assertNull(result.registers)
    }

    private fun romWithProgram(program: ByteArray): ByteArray {
        return TestRom.build().also { program.copyInto(it, destinationOffset = 0x0100) }
    }

    /** LD B,n; LD C,n; LD D,n; LD E,n; LD H,n; LD L,n. */
    private fun loadRegisters(b: Int, c: Int, d: Int, e: Int, h: Int, l: Int): ByteArray {
        return byteArrayOf(
            0x06, b.toByte(),
            0x0E, c.toByte(),
            0x16, d.toByte(),
            0x1E, e.toByte(),
            0x26, h.toByte(),
            0x2E, l.toByte(),
        )
    }

    private companion object {
        val LD_B_B = byteArrayOf(0x40)
        val DI = byteArrayOf(0xF3.toByte())
        val HALT = byteArrayOf(0x76)
        val JR_TO_SELF = byteArrayOf(0x18, 0xFE.toByte())
    }
}
