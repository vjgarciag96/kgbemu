package com.vicgarci.kgbem.screenshot

import com.vicgarci.kgbem.cartridge.TestPrograms.LCD_OFF
import com.vicgarci.kgbem.cartridge.TestPrograms.LOOP
import com.vicgarci.kgbem.cartridge.TestPrograms.WAIT_FOR_V_BLANK
import com.vicgarci.kgbem.cartridge.TestRom
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Runs a tiny ROM whose first frame is white and whose later frames are black.
 */
class RomFrameRunnerTest {

    @Test
    fun run_forOneFrame_returnsTheFirst() {
        val frame = RomFrameRunner(frames = 1).run(TestRom.withProgram(WAIT_FOR_V_BLANK + BLACK_BACKGROUND + LOOP))

        assertEquals(0, frame.shadeAt(0, 0), "the first frame is white")
    }

    @Test
    fun run_forTwoFrames_returnsTheSecond() {
        val frame = RomFrameRunner(frames = 2).run(TestRom.withProgram(WAIT_FOR_V_BLANK + BLACK_BACKGROUND + LOOP))

        assertEquals(3, frame.shadeAt(0, 0), "the second frame is black")
    }

    @Test(timeout = 10_000)
    fun run_withLcdOff_failsAtTheStepLimit() {
        val rom = TestRom.withProgram(LCD_OFF + LOOP)

        val error = assertFailsWith<IllegalStateException> { RomFrameRunner(frames = 1, stepLimit = 20_000).run(rom) }

        assertEquals("Only 0 of 1 frames after 20000 steps", error.message)
    }

    private companion object {
        /** LD A,0xFF; LDH (BGP),A. */
        val BLACK_BACKGROUND = listOf(0x3E, 0xFF, 0xE0, 0x47)
    }
}
