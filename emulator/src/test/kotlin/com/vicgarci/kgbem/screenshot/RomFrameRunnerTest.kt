package com.vicgarci.kgbem.screenshot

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
        val frame = RomFrameRunner(frames = 1).run(rom(WAIT_FOR_V_BLANK + BLACK_BACKGROUND + LOOP))

        assertEquals(0, frame.shadeAt(0, 0), "the first frame is white")
    }

    @Test
    fun run_forTwoFrames_returnsTheSecond() {
        val frame = RomFrameRunner(frames = 2).run(rom(WAIT_FOR_V_BLANK + BLACK_BACKGROUND + LOOP))

        assertEquals(3, frame.shadeAt(0, 0), "the second frame is black")
    }

    @Test(timeout = 10_000)
    fun run_withLcdOff_failsAtTheStepLimit() {
        val rom = rom(LCD_OFF + LOOP)

        val error = assertFailsWith<IllegalStateException> { RomFrameRunner(frames = 1, stepLimit = 20_000).run(rom) }

        assertEquals("Only 0 of 1 frames after 20000 steps", error.message)
    }

    private fun rom(program: List<Int>): ByteArray {
        val bytes = program.map { it.toByte() }.toByteArray()
        return TestRom.build().also { bytes.copyInto(it, destinationOffset = 0x0100) }
    }

    private companion object {
        /** LDH A,(LY); CP 0x90; JR NZ,-6. */
        val WAIT_FOR_V_BLANK = listOf(0xF0, 0x44, 0xFE, 0x90, 0x20, 0xFA)

        /** LD A,0xFF; LDH (BGP),A. */
        val BLACK_BACKGROUND = listOf(0x3E, 0xFF, 0xE0, 0x47)

        /** LD A,0x00; LDH (LCDC),A. */
        val LCD_OFF = listOf(0x3E, 0x00, 0xE0, 0x40)

        /** JR -2. */
        val LOOP = listOf(0x18, 0xFE)
    }
}
