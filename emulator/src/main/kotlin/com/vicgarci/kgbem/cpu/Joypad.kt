package com.vicgarci.kgbem.cpu

/**
 * The DMG joypad, register P1 (0xFF00). Bits 4 and 5 select the d-pad and the action buttons when
 * 0, and bits 0-3 read 0 for each held button of a selected group. Both groups start selected, as
 * the boot ROM leaves them. Calls [requestInterrupt] each time bits 0-3 go from all 1 to any 0, so
 * a button pressed while another selected one is held requests nothing.
 */
internal class Joypad(
    private val requestInterrupt: () -> Unit,
) {

    /** Bits 4 and 5 as last written. */
    private var select = 0

    /** Held buttons of each group, 1 meaning held, in the bit order of P1. */
    private var heldDPad = 0
    private var heldActions = 0

    fun read(address: Int): UByte {
        check(address in ADDRESSES) { "Not the joypad register: $address" }
        return (UNUSED_BITS or select or inputLines()).toUByte()
    }

    /** Selects the groups to read. Selecting the group of a held button can request the interrupt. */
    fun write(address: Int, value: UByte) {
        check(address in ADDRESSES) { "Not the joypad register: $address" }
        updateLines { select = value.toInt() and SELECT_BITS }
    }

    fun press(button: JoypadButton) = updateLines {
        if (button.isDPad) {
            heldDPad = heldDPad or button.mask
        } else {
            heldActions = heldActions or button.mask
        }
    }

    fun release(button: JoypadButton) = updateLines {
        if (button.isDPad) {
            heldDPad = heldDPad and button.mask.inv()
        } else {
            heldActions = heldActions and button.mask.inv()
        }
    }

    private inline fun updateLines(change: () -> Unit) {
        val wereAllHigh = inputLines() == LINE_BITS
        change()
        if (wereAllHigh && inputLines() != LINE_BITS) requestInterrupt()
    }

    /** Bits 0-3 of P1. The groups share the lines, so with both selected either pulls one low. */
    private fun inputLines(): Int {
        var held = 0
        if (select and SELECT_D_PAD == 0) held = held or heldDPad
        if (select and SELECT_ACTIONS == 0) held = held or heldActions
        return held.inv() and LINE_BITS
    }

    private val JoypadButton.isDPad: Boolean
        get() = when (this) {
            JoypadButton.RIGHT, JoypadButton.LEFT, JoypadButton.UP, JoypadButton.DOWN -> true
            JoypadButton.A, JoypadButton.B, JoypadButton.SELECT, JoypadButton.START -> false
        }

    private val JoypadButton.mask: Int
        get() = when (this) {
            JoypadButton.RIGHT, JoypadButton.A -> 0x01
            JoypadButton.LEFT, JoypadButton.B -> 0x02
            JoypadButton.UP, JoypadButton.SELECT -> 0x04
            JoypadButton.DOWN, JoypadButton.START -> 0x08
        }

    companion object {
        val ADDRESSES: IntRange = 0xFF00..0xFF00

        private const val SELECT_D_PAD = 0x10
        private const val SELECT_ACTIONS = 0x20
        private const val SELECT_BITS = SELECT_D_PAD or SELECT_ACTIONS
        private const val LINE_BITS = 0x0F
        private const val UNUSED_BITS = 0xC0
    }
}
