package com.vicgarci.kgbem.cpu

import kotlin.test.Test
import kotlin.test.assertEquals

class PostBootCPUTest {

    private val memory = Array(0x10000) { 0.toUByte() }
    private val cpu = CPU.postBoot(MemoryBus(memory))

    @Test
    fun postBoot_startsAtCartridgeEntryPointWithPostBootStack() {
        memory[0x0100] = 0xF5.toUByte() // PUSH AF opcode

        cpu.step()

        // AF = 0x01B0 pushed below SP = 0xFFFE
        assertEquals(
            listOf(0x01, 0xB0).map { it.toUByte() },
            listOf(memory[0xFFFD], memory[0xFFFC]),
        )
    }
}
