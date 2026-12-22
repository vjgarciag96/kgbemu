package com.vicgarci.kgbem.blargg

import com.vicgarci.kgbem.cartridge.TestPrograms.LCD_OFF
import com.vicgarci.kgbem.cartridge.TestPrograms.LOOP
import com.vicgarci.kgbem.cartridge.TestPrograms.WAIT_FOR_V_BLANK
import com.vicgarci.kgbem.cartridge.TestRom
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Test

/**
 * Runs tiny ROMs that wait for the first V-Blank (so one frame arrives before the result, after
 * about 6 150 steps), print "Passed" or "Failed" on the serial port, then loop on `JR -2`: 12
 * T-cycles a step, so each later frame takes about 5 850 steps.
 */
class BlarggRomRunnerTest {

    @Test
    fun run_withoutFramesAfterPassed_returnsNoFrame() {
        val result = BlarggRomRunner().run(rom(print("Passed") + LOOP))

        assertNull(result.lastFrame, "a frame arrived before \"Passed\", but none was asked for")
    }

    @Test
    fun run_withFramesAfterPassed_returnsLastFrame() {
        val result = BlarggRomRunner(framesAfterPassed = 1).run(rom(print("Passed") + LOOP))

        assertNotNull(result.lastFrame)
    }

    @Test
    fun run_withFramesAfterPassed_stopsOnceThoseFramesArrived() {
        val result = BlarggRomRunner(stepLimit = 20_000, framesAfterPassed = 2).run(rom(print("Passed") + LOOP))

        assertEquals(false, result.stepLimitHit, "two frames after \"Passed\" arrive by about 17 900 steps: $result")
    }

    @Test
    fun run_withFramesAfterPassed_countsOnlyFramesAfterPassed() {
        val result = BlarggRomRunner(stepLimit = 20_000, framesAfterPassed = 3).run(rom(print("Passed") + LOOP))

        assertEquals(true, result.stepLimitHit, "three frames after \"Passed\" need about 23 700 steps: $result")
    }

    @Test(timeout = 10_000)
    fun run_waitingForFramesWithLcdOff_stopsAtStepLimit() {
        val result = BlarggRomRunner(stepLimit = 20_000, framesAfterPassed = 1).run(rom(print("Passed") + LCD_OFF + LOOP))

        assertEquals(true, result.stepLimitHit, "no frame ever arrives with the LCD off: $result")
    }

    @Test
    fun run_failedRomWithFramesAfterPassed_doesNotWaitForFrames() {
        val result = BlarggRomRunner(stepLimit = 20_000, framesAfterPassed = 1).run(rom(print("Failed") + LCD_OFF + LOOP))

        assertEquals(false, result.stepLimitHit, "a failed run stops without waiting for frames: $result")
    }

    private fun rom(program: List<Int>): ByteArray = TestRom.withProgram(WAIT_FOR_V_BLANK + program)

    private companion object {
        /** For each letter: LD A,c; LDH (SB),A; LD A,0x81; LDH (SC),A. */
        fun print(text: String): List<Int> =
            text.flatMap { char -> listOf(0x3E, char.code, 0xE0, 0x01, 0x3E, 0x81, 0xE0, 0x02) }
    }
}
