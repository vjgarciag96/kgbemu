package com.vicgarci.kgbem.blargg

import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.test.assertTrue

/**
 * Runs each of Blargg's cpu_instrs individual test ROMs and checks it reports "Passed" on the
 * serial port.
 */
@RunWith(Parameterized::class)
class BlarggCpuInstrsTest(
    private val romName: String,
) {

    @Test
    fun romPasses() {
        SKIPPED_ROMS[romName]?.let { reason ->
            // Gradle's JUnit 4 reports drop assumption messages, so also print the reason.
            println("Skipping $romName: $reason")
            assumeTrue(reason, false)
        }
        val rom = loadRom(romName)

        val result = BlarggRomRunner().run(rom)

        assertTrue(
            result.passed,
            "$romName did not pass (step limit hit: ${result.stepLimitHit}, " +
                "CPU error: ${result.cpuError}). " +
                "Serial output:\n${result.output}",
        )
    }

    private fun loadRom(name: String): ByteArray {
        val path = "/blargg/cpu_instrs/individual/$name.gb"
        val stream = javaClass.getResourceAsStream(path) ?: error("Missing test ROM $path")
        return stream.use { it.readBytes() }
    }

    companion object {

        private val SKIPPED_ROMS = mapOf(
            "02-interrupts" to "waits for the timer (DIV/TIMA/TMA/TAC), which is not implemented yet",
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun roms(): List<String> = listOf(
            "01-special",
            "02-interrupts",
            "03-op sp,hl",
            "04-op r,imm",
            "05-op rp",
            "06-ld r,r",
            "07-jr,jp,call,ret,rst",
            "08-misc instrs",
            "09-op r,r",
            "10-bit ops",
            "11-op a,(hl)",
        )
    }
}
