package com.vicgarci.kgbem.loop

import com.vicgarci.kgbem.cartridge.TestPrograms.LCD_OFF
import com.vicgarci.kgbem.cartridge.TestPrograms.LOOP
import com.vicgarci.kgbem.cartridge.TestRom
import com.vicgarci.kgbem.loadTestRom
import com.vicgarci.kgbem.screenshot.FrameCollector
import com.vicgarci.kgbem.screenshot.ReferenceScreenshot
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class GameBoyTest {

    private val frames = FrameCollector()

    @Test
    fun runFrame_withDmgAcid2_showsTheReferencePicture() {
        val gameBoy = GameBoy.withRom(loadTestRom("/dmg-acid2/dmg-acid2.gb"), frames)

        repeat(10) { gameBoy.runFrame() }

        ReferenceScreenshot.load("/dmg-acid2/reference-dmg.png").assertMatches(assertNotNull(frames.lastFrame))
    }

    @Test
    fun runFrame_deliversOneFrameEach_withoutDrifting() {
        val gameBoy = GameBoy.withRom(TestRom.withProgram(TWENTY_CYCLE_LOOP), frames)

        repeat(1_000) { index ->
            gameBoy.runFrame()
            assertEquals(index + 1, frames.count)
        }
    }

    @Test(timeout = 10_000)
    fun runFrame_withLcdOff_returnsWithoutAFrame() {
        val gameBoy = GameBoy.withRom(TestRom.withProgram(LCD_OFF + LOOP), frames)

        repeat(3) { gameBoy.runFrame() }

        assertEquals(0, frames.count)
    }

    @Test
    fun withRom_withoutACartridgeHeader_fails() {
        assertFailsWith<IllegalArgumentException> { GameBoy.withRom(ByteArray(16), frames) }
    }

    private companion object {
        /** NOP; NOP; JR -4. A frame is not a whole number of these. */
        val TWENTY_CYCLE_LOOP = listOf(0x00, 0x00, 0x18, 0xFC)
    }
}
