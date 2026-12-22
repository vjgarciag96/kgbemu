package com.vicgarci.kgbem.cartridge

/**
 * Pieces of machine code to put together for [TestRom.withProgram].
 */
object TestPrograms {

    /** LDH A,(LY); CP 0x90; JR NZ,-6. */
    val WAIT_FOR_V_BLANK = listOf(0xF0, 0x44, 0xFE, 0x90, 0x20, 0xFA)

    /** LD A,0x00; LDH (LCDC),A. */
    val LCD_OFF = listOf(0x3E, 0x00, 0xE0, 0x40)

    /** JR -2. */
    val LOOP = listOf(0x18, 0xFE)
}
