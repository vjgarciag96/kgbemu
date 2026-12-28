package com.vicgarci.kgbem.cpu

import kotlin.test.Test
import kotlin.test.assertEquals

class JoypadTest {

    private var interruptRequests = 0
    private val joypad = Joypad(requestInterrupt = { interruptRequests++ })

    // Selection and unused bits

    @Test
    fun read_initially_hasBothGroupsSelectedAndNothingHeld() {
        assertEquals(0xCF.toUByte(), joypad.read(P1))
    }

    @Test
    fun read_returnsSelectBitsAsWrittenAndUnusedBitsSet() {
        val reads = listOf(0x00, 0x10, 0x20, 0x30).map { select ->
            joypad.write(P1, select.toUByte())
            joypad.read(P1)
        }

        assertEquals(listOf(0xCF, 0xDF, 0xEF, 0xFF).map { it.toUByte() }, reads)
    }

    @Test
    fun write_ignoresButtonAndUnusedBits() {
        joypad.write(P1, 0xCF.toUByte())
        val afterOnes = joypad.read(P1)
        joypad.press(JoypadButton.A)
        joypad.write(P1, 0x1F.toUByte())
        val afterOnesOverHeldButton = joypad.read(P1)

        assertEquals(listOf(0xCF.toUByte(), 0xDE.toUByte()), listOf(afterOnes, afterOnesOverHeldButton))
    }

    // Reads

    @Test
    fun read_withDPadSelected_clearsTheBitOfTheHeldDirection() {
        joypad.write(P1, SELECT_D_PAD)

        assertEquals(
            mapOf(
                JoypadButton.RIGHT to 0xEE.toUByte(),
                JoypadButton.LEFT to 0xED.toUByte(),
                JoypadButton.UP to 0xEB.toUByte(),
                JoypadButton.DOWN to 0xE7.toUByte(),
                JoypadButton.A to 0xEF.toUByte(),
                JoypadButton.B to 0xEF.toUByte(),
                JoypadButton.SELECT to 0xEF.toUByte(),
                JoypadButton.START to 0xEF.toUByte(),
            ),
            readWithEachButtonHeld(),
        )
    }

    @Test
    fun read_withActionsSelected_clearsTheBitOfTheHeldAction() {
        joypad.write(P1, SELECT_ACTIONS)

        assertEquals(
            mapOf(
                JoypadButton.RIGHT to 0xDF.toUByte(),
                JoypadButton.LEFT to 0xDF.toUByte(),
                JoypadButton.UP to 0xDF.toUByte(),
                JoypadButton.DOWN to 0xDF.toUByte(),
                JoypadButton.A to 0xDE.toUByte(),
                JoypadButton.B to 0xDD.toUByte(),
                JoypadButton.SELECT to 0xDB.toUByte(),
                JoypadButton.START to 0xD7.toUByte(),
            ),
            readWithEachButtonHeld(),
        )
    }

    @Test
    fun read_withNoGroupSelected_showsNoHeldButton() {
        joypad.write(P1, SELECT_NONE)

        JoypadButton.entries.forEach(joypad::press)

        assertEquals(0xFF.toUByte(), joypad.read(P1))
    }

    @Test
    fun read_withBothGroupsSelected_combinesThem() {
        joypad.write(P1, SELECT_BOTH)

        joypad.press(JoypadButton.RIGHT)
        joypad.press(JoypadButton.START)

        assertEquals(0xC6.toUByte(), joypad.read(P1))
    }

    @Test
    fun release_keepsOtherButtonsHeld() {
        joypad.write(P1, SELECT_ACTIONS)
        joypad.press(JoypadButton.A)
        joypad.press(JoypadButton.B)

        joypad.release(JoypadButton.A)

        assertEquals(0xDD.toUByte(), joypad.read(P1))
    }

    @Test
    fun release_withBothGroupsSelected_keepsLineLowWhileTheOtherGroupHoldsIt() {
        joypad.write(P1, SELECT_BOTH)
        joypad.press(JoypadButton.RIGHT)
        joypad.press(JoypadButton.A)

        joypad.release(JoypadButton.RIGHT)

        assertEquals(0xCE.toUByte(), joypad.read(P1))
    }

    // Interrupt

    @Test
    fun press_inSelectedGroup_requestsInterrupt() {
        joypad.write(P1, SELECT_ACTIONS)

        joypad.press(JoypadButton.A)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun press_inUnselectedGroup_doesNotRequestInterrupt() {
        joypad.write(P1, SELECT_ACTIONS)

        joypad.press(JoypadButton.RIGHT)

        assertEquals(0, interruptRequests)
    }

    @Test
    fun press_ofHeldButton_doesNotRequestAnotherInterrupt() {
        joypad.press(JoypadButton.A)

        joypad.press(JoypadButton.A)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun press_whileAnotherSelectedButtonIsHeld_doesNotRequestAnotherInterrupt() {
        joypad.press(JoypadButton.A)

        joypad.press(JoypadButton.B)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun press_afterEveryButtonIsReleased_requestsAnotherInterrupt() {
        joypad.press(JoypadButton.A)
        joypad.release(JoypadButton.A)

        joypad.press(JoypadButton.B)

        assertEquals(2, interruptRequests)
    }

    @Test
    fun press_whileOnlyAnUnselectedButtonIsHeld_requestsInterrupt() {
        joypad.write(P1, SELECT_ACTIONS)
        joypad.press(JoypadButton.RIGHT)

        joypad.press(JoypadButton.A)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun release_doesNotRequestInterrupt() {
        joypad.press(JoypadButton.A)
        interruptRequests = 0

        joypad.release(JoypadButton.A)

        assertEquals(0, interruptRequests)
    }

    @Test
    fun write_selectingGroupWithHeldButton_requestsInterrupt() {
        joypad.write(P1, SELECT_NONE)
        joypad.press(JoypadButton.A)

        joypad.write(P1, SELECT_ACTIONS)

        assertEquals(1, interruptRequests)
    }

    @Test
    fun write_deselectingGroupWithHeldButton_doesNotRequestInterrupt() {
        joypad.press(JoypadButton.A)
        interruptRequests = 0

        joypad.write(P1, SELECT_NONE)

        assertEquals(0, interruptRequests)
    }

    /** P1 while each button is the only one held. */
    private fun readWithEachButtonHeld(): Map<JoypadButton, UByte> {
        return JoypadButton.entries.associateWith { button ->
            joypad.press(button)
            joypad.read(P1).also { joypad.release(button) }
        }
    }

    private companion object {
        const val P1 = 0xFF00
        val SELECT_BOTH = 0x00.toUByte()
        val SELECT_ACTIONS = 0x10.toUByte()
        val SELECT_D_PAD = 0x20.toUByte()
        val SELECT_NONE = 0x30.toUByte()
    }
}
