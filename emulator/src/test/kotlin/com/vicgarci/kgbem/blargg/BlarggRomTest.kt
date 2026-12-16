package com.vicgarci.kgbem.blargg

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.test.assertTrue

/**
 * Runs each of Blargg's test ROMs and checks it reports "Passed" on the serial port.
 *
 * @param romPath path of the ROM under the `/blargg/` resources, without the `.gb` extension.
 */
@RunWith(Parameterized::class)
class BlarggRomTest(
    private val romPath: String,
) {

    @Test
    fun romPasses() {
        val rom = loadRom(romPath)

        val result = BlarggRomRunner().run(rom)

        assertTrue(
            result.passed,
            "$romPath did not pass (step limit hit: ${result.stepLimitHit}, " +
                "CPU error: ${result.cpuError}). " +
                "Serial output:\n${result.output}",
        )
    }

    private fun loadRom(path: String): ByteArray {
        val resource = "/blargg/$path.gb"
        val stream = javaClass.getResourceAsStream(resource) ?: error("Missing test ROM $resource")
        return stream.use { it.readBytes() }
    }

    companion object {

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun roms(): List<String> = listOf(
            "cpu_instrs/individual/01-special",
            "cpu_instrs/individual/02-interrupts",
            "cpu_instrs/individual/03-op sp,hl",
            "cpu_instrs/individual/04-op r,imm",
            "cpu_instrs/individual/05-op rp",
            "cpu_instrs/individual/06-ld r,r",
            "cpu_instrs/individual/07-jr,jp,call,ret,rst",
            "cpu_instrs/individual/08-misc instrs",
            "cpu_instrs/individual/09-op r,r",
            "cpu_instrs/individual/10-bit ops",
            "cpu_instrs/individual/11-op a,(hl)",
            "instr_timing/instr_timing",
        )
    }
}
