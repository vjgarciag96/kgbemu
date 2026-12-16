package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.cpu.FlagsRegister.Companion.toUByte
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * T-cycles reported by [CPU.step], checked against the instr_timing readme tables (M-cycles × 4).
 */
class CPUCyclesTest {

    private val registers = Registers(
        0x1.toUByte(),
        0.toUByte(),
        0.toUByte(),
        0xFF.toUByte(),
        0.toUByte(),
        0.toUByte(),
        0.toUByte(),
        0.toUByte(),
    )

    private val programCounter = ProgramCounter(0.toUShort())
    private val memory = Array(0x10000) { 0.toUByte() }
    private val memoryBus = MemoryBus(memory)
    private val stackPointer = StackPointer(0xFFFE.toUShort())

    private val cpu = CPU(
        registers,
        programCounter,
        memoryBus,
        stackPointer,
    )

    @Test
    fun step_advancesTimerByItsTCycles() {
        memoryBus.writeByte(0xFF07.toUShort(), 0x05.toUByte()) // TAC: TIMA every 16 T-cycles
        memory[0] = 0xFA.toUByte() // LD A,(nn), 16 T-cycles
        memory[1] = 0x00.toUByte()
        memory[2] = 0xC0.toUByte()

        cpu.step()

        assertEquals(0x01.toUByte(), memoryBus.readByte(0xFF05.toUShort()), "TIMA")
    }

    @Test
    fun nop_takes4() {
        memory[0] = 0x00.toUByte() // NOP

        val cycles = cpu.step()

        assertEquals(4, cycles, "NOP")
    }

    @Test
    fun loadRegisterImmediate_takes8() {
        memory[0] = 0x06.toUByte() // LD B,d8
        memory[1] = 0x42.toUByte()

        val cycles = cpu.step()

        assertEquals(8, cycles, "LD B,d8")
    }

    @Test
    fun loadAccumulatorFromImmediateAddress_takes16() {
        memory[0] = 0xFA.toUByte() // LD A,(nn)
        memory[1] = 0x00.toUByte()
        memory[2] = 0xC0.toUByte()

        val cycles = cpu.step()

        assertEquals(16, cycles, "LD A,(nn)")
    }

    @Test
    fun loadAccumulatorFromHighImmediateAddress_takes12() {
        memory[0] = 0xF0.toUByte() // LDH A,(n)
        memory[1] = 0x80.toUByte()

        val cycles = cpu.step()

        assertEquals(12, cycles, "LDH A,(n)")
    }

    @Test
    fun jumpRelativeNotZero_taken_takes12() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = false).toUByte()
        memory[0] = 0x20.toUByte() // JR NZ,e
        memory[1] = 0x05.toUByte()

        val cycles = cpu.step()

        assertEquals(12, cycles, "JR NZ taken")
    }

    @Test
    fun jumpRelativeNotZero_notTaken_takes8() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = true).toUByte()
        memory[0] = 0x20.toUByte() // JR NZ,e
        memory[1] = 0x05.toUByte()

        val cycles = cpu.step()

        assertEquals(8, cycles, "JR NZ not taken")
    }

    @Test
    fun jumpRelativeNotZero_notTakenAfterTakenBranch_takes8() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = true).toUByte()
        memory[0] = 0x18.toUByte() // JR e (always taken)
        memory[1] = 0x00.toUByte()
        memory[2] = 0x20.toUByte() // JR NZ,e
        memory[3] = 0x05.toUByte()
        cpu.step()

        val cycles = cpu.step()

        assertEquals(8, cycles, "JR NZ not taken, right after a taken JR")
    }

    @Test
    fun jumpNotZero_taken_takes16() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = false).toUByte()
        memory[0] = 0xC2.toUByte() // JP NZ,nn
        memory[1] = 0x00.toUByte()
        memory[2] = 0x10.toUByte()

        val cycles = cpu.step()

        assertEquals(16, cycles, "JP NZ taken")
    }

    @Test
    fun jumpNotZero_notTaken_takes12() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = true).toUByte()
        memory[0] = 0xC2.toUByte() // JP NZ,nn
        memory[1] = 0x00.toUByte()
        memory[2] = 0x10.toUByte()

        val cycles = cpu.step()

        assertEquals(12, cycles, "JP NZ not taken")
    }

    @Test
    fun callNotZero_taken_takes24() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = false).toUByte()
        memory[0] = 0xC4.toUByte() // CALL NZ,nn
        memory[1] = 0x00.toUByte()
        memory[2] = 0x10.toUByte()

        val cycles = cpu.step()

        assertEquals(24, cycles, "CALL NZ taken")
    }

    @Test
    fun callNotZero_notTaken_takes12() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = true).toUByte()
        memory[0] = 0xC4.toUByte() // CALL NZ,nn
        memory[1] = 0x00.toUByte()
        memory[2] = 0x10.toUByte()

        val cycles = cpu.step()

        assertEquals(12, cycles, "CALL NZ not taken")
    }

    @Test
    fun returnNotZero_taken_takes20() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = false).toUByte()
        memory[0] = 0xC0.toUByte() // RET NZ

        val cycles = cpu.step()

        assertEquals(20, cycles, "RET NZ taken")
    }

    @Test
    fun returnNotZero_notTaken_takes8() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(zero = true).toUByte()
        memory[0] = 0xC0.toUByte() // RET NZ

        val cycles = cpu.step()

        assertEquals(8, cycles, "RET NZ not taken")
    }

    @Test
    fun returnUnconditional_takes16() {
        memory[0] = 0xC9.toUByte() // RET

        val cycles = cpu.step()

        assertEquals(16, cycles, "RET")
    }

    @Test
    fun prefixedRegisterOperation_takes8() {
        memory[0] = 0xCB.toUByte()
        memory[1] = 0x00.toUByte() // RLC B

        val cycles = cpu.step()

        assertEquals(8, cycles, "RLC B")
    }

    @Test
    fun prefixedBitTestAtHl_takes12() {
        memory[0] = 0xCB.toUByte()
        memory[1] = 0x46.toUByte() // BIT 0,(HL)

        val cycles = cpu.step()

        assertEquals(12, cycles, "BIT 0,(HL)")
    }

    @Test
    fun prefixedRotateAtHl_takes16() {
        memory[0] = 0xCB.toUByte()
        memory[1] = 0x06.toUByte() // RLC (HL)

        val cycles = cpu.step()

        assertEquals(16, cycles, "RLC (HL)")
    }

    @Test
    fun interruptDispatch_takes20() {
        memory[0] = 0xFB.toUByte() // EI
        memory[1] = 0x00.toUByte() // NOP
        cpu.step()
        cpu.step()
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)

        val cycles = cpu.step()

        assertEquals(20, cycles, "interrupt dispatch")
    }

    @Test
    fun halt_takes4() {
        memory[0] = 0x76.toUByte() // HALT

        val cycles = cpu.step()

        assertEquals(4, cycles, "HALT")
    }

    @Test
    fun stop_takes4() {
        memory[0] = 0x10.toUByte() // STOP

        val cycles = cpu.step()

        assertEquals(4, cycles, "STOP")
    }

    @Test
    fun haltedStep_takes4() {
        memory[0] = 0x76.toUByte() // HALT
        cpu.step()

        val cycles = cpu.step()

        assertEquals(4, cycles, "halted step")
    }
}
