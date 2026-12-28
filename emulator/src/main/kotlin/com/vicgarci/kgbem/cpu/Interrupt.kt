package com.vicgarci.kgbem.cpu

/**
 * Interrupt sources by their bit in IF (0xFF0F) and IE (0xFFFF).
 */
enum class Interrupt(val bit: Int) {
    VBLANK(0),
    STAT(1),
    TIMER(2),
    JOYPAD(4),
}
