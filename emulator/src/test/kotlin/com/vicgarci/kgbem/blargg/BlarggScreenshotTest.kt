package com.vicgarci.kgbem.blargg

import com.vicgarci.kgbem.loadTestRom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Checks the background the PPU draws for a whole ROM run against a screenshot taken with other
 * emulators (see `instr_timing-dmg-cgb.txt` beside the image).
 */
class BlarggScreenshotTest {

    @Test
    fun instrTiming_matchesReferenceScreenshot() {
        val rom = loadTestRom("/blargg/instr_timing/instr_timing.gb")
        val reference = ReferenceScreenshot.load("/blargg/instr_timing/instr_timing-dmg-cgb.png")

        val result = BlarggRomRunner(framesAfterPassed = 5).run(rom)

        assertTrue(result.passed, "instr_timing did not pass: $result")
        val frame = assertNotNull(result.lastFrame, "no frame delivered after \"Passed\": $result")
        val comparison = reference.compareWith(frame)
        assertEquals(0, comparison.differingPixels, comparison.toString())
    }
}
