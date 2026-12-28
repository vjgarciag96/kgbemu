package com.vicgarci.kgbem.cpu

import kotlin.test.Test
import kotlin.test.assertEquals

/** The joypad interrupt from a button press to the CPU's dispatch. */
class JoypadInterruptTest {

    private val memoryBus = MemoryBus()
    private val programCounter = ProgramCounter.postBoot().apply { setTo(PROGRAM) }
    private val cpu = CPU.postBoot(memoryBus, programCounter = programCounter)

    @Test
    fun press_whileHalted_dispatchesToJoypadVector() {
        memoryBus.writeByte(IE, 0x10.toUByte())
        runEiThenHalt()

        memoryBus.press(JoypadButton.START)
        cpu.step()

        assertEquals(0x0060.toUShort(), programCounter.get())
    }

    @Test
    fun dispatch_clearsJoypadInterruptFlag() {
        memoryBus.writeByte(IE, 0x10.toUByte())
        runEiThenHalt()

        memoryBus.press(JoypadButton.START)
        cpu.step()

        assertEquals(0x00.toUByte(), memoryBus.readByte(IF))
    }

    @Test
    fun press_withJoypadInterruptDisabled_leavesCpuHalted() {
        runEiThenHalt()

        memoryBus.press(JoypadButton.START)
        cpu.step()

        assertEquals((PROGRAM + 2u).toUShort(), programCounter.get())
    }

    private fun runEiThenHalt() {
        memoryBus.writeByte(PROGRAM, 0xFB.toUByte()) // EI
        memoryBus.writeByte((PROGRAM + 1u).toUShort(), 0x76.toUByte()) // HALT
        repeat(2) { cpu.step() }
    }

    private companion object {
        val PROGRAM = 0xC000.toUShort()
        val IF = 0xFF0F.toUShort()
        val IE = 0xFFFF.toUShort()
    }
}
