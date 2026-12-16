package com.vicgarci.kgbem.blargg

import com.vicgarci.kgbem.loadTestRom
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.test.assertTrue

/**
 * Runs each of Blargg's test ROMs and checks it reports "Passed" on the serial port.
 */
@RunWith(Parameterized::class)
class BlarggRomTest(
    private val romCase: RomCase,
) {

    @Test
    fun romPasses() {
        val rom = loadTestRom("/blargg/${romCase.path}.gb")

        val result = BlarggRomRunner(romCase.stepLimit).run(rom)

        assertTrue(
            result.passed,
            "${romCase.path} did not pass (step limit hit: ${result.stepLimitHit}, " +
                "CPU error: ${result.cpuError}). " +
                "Serial output:\n${result.output}",
        )
    }

    /**
     * @param path path of the ROM under the `/blargg/` resources, without the `.gb` extension.
     * @param stepLimit steps after which the run gives up.
     */
    data class RomCase(
        val path: String,
        val stepLimit: Long = BlarggRomRunner.STEP_LIMIT,
    ) {
        override fun toString(): String = path
    }

    companion object {

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun roms(): List<RomCase> = listOf(
            RomCase("cpu_instrs/individual/01-special"),
            RomCase("cpu_instrs/individual/02-interrupts"),
            RomCase("cpu_instrs/individual/03-op sp,hl"),
            RomCase("cpu_instrs/individual/04-op r,imm"),
            RomCase("cpu_instrs/individual/05-op rp"),
            RomCase("cpu_instrs/individual/06-ld r,r"),
            RomCase("cpu_instrs/individual/07-jr,jp,call,ret,rst"),
            RomCase("cpu_instrs/individual/08-misc instrs"),
            RomCase("cpu_instrs/individual/09-op r,r"),
            RomCase("cpu_instrs/individual/10-bit ops"),
            RomCase("cpu_instrs/individual/11-op a,(hl)"),
            // Runs all 11 tests above in one ROM; reports after about 24.6 million steps.
            RomCase("cpu_instrs/cpu_instrs", stepLimit = 50_000_000L),
            RomCase("instr_timing/instr_timing"),
        )
    }
}
