package com.vicgarci.kgbem.mooneye

import com.vicgarci.kgbem.cartridge.TestPrograms.LOOP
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
        val rom = TestRom.withProgram(loadRegisters(3, 5, 8, 13, 21, 34) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertTrue(result.passed, "run should pass: $result")
    }

    @Test
    fun run_reportsRegistersWhenLdBBExecutes() {
        val rom = TestRom.withProgram(loadRegisters(3, 5, 8, 13, 21, 34) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertEquals(listOf(3, 5, 8, 13, 21, 34).map { it.toUByte() }, result.registers)
    }

    @Test
    fun run_withFailureRegistersAtLdBB_fails() {
        val rom = TestRom.withProgram(loadRegisters(0x42, 0x42, 0x42, 0x42, 0x42, 0x42) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertFalse(result.passed, "run should fail: $result")
    }

    @Test
    fun run_withOneRegisterOff_fails() {
        val rom = TestRom.withProgram(loadRegisters(3, 5, 8, 13, 21, 35) + LD_B_B)

        val result = MooneyeRomRunner().run(rom)

        assertFalse(result.passed, "run should fail: $result")
    }

    @Test
    fun run_haltedBeforeLdBB_doesNotPass() {
        val rom = TestRom.withProgram(DI + loadRegisters(3, 5, 8, 13, 21, 34) + HALT + LD_B_B)

        val result = MooneyeRomRunner(stepLimit = 1_000).run(rom)

        assertFalse(result.passed, "LD B,B after a HALT that never wakes never runs: $result")
    }

    @Test
    fun run_withoutLdBB_hitsStepLimit() {
        val rom = TestRom.withProgram(LOOP)

        val result = MooneyeRomRunner(stepLimit = 1_000).run(rom)

        assertEquals(
            MooneyeRomRunner.RunResult(registers = null, stepLimitHit = true, steps = 1_000),
            result,
        )
    }

    @Test
    fun run_withUndecodableOpcode_reportsCpuError() {
        val rom = TestRom.withProgram(listOf(0xD3))

        val result = MooneyeRomRunner().run(rom)

        assertNotNull(result.cpuError, "run should report the CPU error: $result")
    }

    @Test
    fun run_withUndecodableOpcode_fails() {
        val rom = TestRom.withProgram(listOf(0xD3))

        val result = MooneyeRomRunner().run(rom)

        assertNull(result.registers)
    }

    /** LD B,n; LD C,n; LD D,n; LD E,n; LD H,n; LD L,n. */
    private fun loadRegisters(b: Int, c: Int, d: Int, e: Int, h: Int, l: Int): List<Int> {
        return listOf(
            0x06, b,
            0x0E, c,
            0x16, d,
            0x1E, e,
            0x26, h,
            0x2E, l,
        )
    }

    private companion object {
        val LD_B_B = listOf(0x40)
        val DI = listOf(0xF3)
        val HALT = listOf(0x76)
    }
}
