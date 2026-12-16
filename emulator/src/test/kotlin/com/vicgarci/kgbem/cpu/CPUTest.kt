package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.cpu.FlagsRegister.Companion.toFlagsRegister
import com.vicgarci.kgbem.cpu.FlagsRegister.Companion.toUByte
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CPUTest {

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

    private var programCounter = ProgramCounter(0.toUShort())
    private val memory = Array(0x10000) { 0.toUByte() }
    private val memoryBus = MemoryBus(memory)
    private val stackPointer = StackPointer(0xFFFF.toUShort())

    private val cpu = CPU(
        registers,
        programCounter,
        memoryBus,
        stackPointer,
    )

    @Test
    fun add_immediate() {
        registers.a = 0x10.toUByte()
        memory[0] = 0xC6.toUByte() // ADD A, n opcode
        memory[1] = 0x05.toUByte()

        cpu.step()

        assertEquals(0x15.toUByte(), registers.a)
    }

    @Test
    fun adc_immediate() {
        registers.a = 0x10.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()
        memory[0] = 0xCE.toUByte() // ADC A, n opcode
        memory[1] = 0x01.toUByte()

        cpu.step()

        assertEquals(0x12.toUByte(), registers.a)
    }

    @Test
    fun sub_immediate() {
        registers.a = 0x10.toUByte()
        memory[0] = 0xD6.toUByte() // SUB n opcode
        memory[1] = 0x01.toUByte()

        cpu.step()

        assertEquals(0x0F.toUByte(), registers.a)
    }

    @Test
    fun sbc_immediate() {
        registers.a = 0x10.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()
        memory[0] = 0xDE.toUByte() // SBC A, n opcode
        memory[1] = 0x01.toUByte()

        cpu.step()

        assertEquals(0x0E.toUByte(), registers.a)
    }

    @Test
    fun and_immediate() {
        registers.a = 0xF0.toUByte()
        memory[0] = 0xE6.toUByte() // AND n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(0x00.toUByte(), registers.a)
    }

    @Test
    fun xor_immediate() {
        registers.a = 0xFF.toUByte()
        memory[0] = 0xEE.toUByte() // XOR n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(0xF0.toUByte(), registers.a)
    }

    @Test
    fun or_immediate() {
        registers.a = 0xF0.toUByte()
        memory[0] = 0xF6.toUByte() // OR n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(0xFF.toUByte(), registers.a)
    }

    @Test
    fun sub_memoryAtHl() {
        registers.a = 0x10.toUByte()
        registers.hl = 0x1234.toUShort()
        memory[0x1234] = 0x05.toUByte()
        memory[0] = 0x96.toUByte() // SUB (HL) opcode

        cpu.step()

        assertEquals(0x0B.toUByte(), registers.a)
    }

    @Test
    fun and_zeroResult_setsZeroAndHalfCarryAndClearsCarry() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = false,
            carry = true,
        ).toUByte()
        memory[0] = 0xE6.toUByte() // AND n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(
            FlagsRegister(zero = true, subtract = false, halfCarry = true, carry = false),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun and_nonZeroResult_clearsZeroFlag() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()
        memory[0] = 0xE6.toUByte() // AND n opcode
        memory[1] = 0x30.toUByte()

        cpu.step()

        assertFalse(registers.f.toFlagsRegister().zero, "AND with a non-zero result must clear the zero flag")
    }

    @Test
    fun xor_zeroResult_setsOnlyZeroFlag() {
        registers.a = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = true,
            carry = true,
        ).toUByte()
        memory[0] = 0xEE.toUByte() // XOR n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(
            FlagsRegister(zero = true, subtract = false, halfCarry = false, carry = false),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun or_nonZeroResult_clearsAllFlags() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = true,
            carry = true,
        ).toUByte()
        memory[0] = 0xF6.toUByte() // OR n opcode
        memory[1] = 0x0F.toUByte()

        cpu.step()

        assertEquals(FlagsRegisterFixtures.FLAGS_NOT_SET, registers.f.toFlagsRegister())
    }

    @Test
    fun cp_immediate() {
        registers.a = 0x10.toUByte()
        memory[0] = 0xFE.toUByte() // CP n opcode
        memory[1] = 0x10.toUByte()

        cpu.step()

        assertTrue(registers.f.toFlagsRegister().zero)
        assertEquals(0x10.toUByte(), registers.a)
    }

    @Test
    fun add_sp_signedOffset() {
        stackPointer.setTo(0xFFF0.toUShort())
        memory[0] = 0xE8.toUByte() // ADD SP, e8 opcode
        memory[1] = 0x10.toUByte() // +16

        cpu.step()

        assertEquals(0x0000.toUShort(), stackPointer.get())
        assertFalse(registers.f.toFlagsRegister().zero)
        assertFalse(registers.f.toFlagsRegister().subtract)
        assertTrue(registers.f.toFlagsRegister().carry)
        assertFalse(registers.f.toFlagsRegister().halfCarry)
    }

    @Test
    fun add_sp_wrapAround_setsCarryAndHalfCarry() {
        stackPointer.setTo(0xFFFE.toUShort())
        memory[0] = 0xE8.toUByte() // ADD SP, e8 opcode
        memory[1] = 0x0F.toUByte() // +15

        cpu.step()

        assertEquals(0x000D.toUShort(), stackPointer.get())
        assertFalse(registers.f.toFlagsRegister().zero)
        assertFalse(registers.f.toFlagsRegister().subtract)
        assertTrue(registers.f.toFlagsRegister().carry)
        assertTrue(registers.f.toFlagsRegister().halfCarry)
    }

    @Test
    fun load_hl_sp_signedOffset() {
        stackPointer.setTo(0x0001.toUShort())
        memory[0] = 0xF8.toUByte() // LD HL, SP+e8 opcode
        memory[1] = 0xFE.toUByte() // -2

        cpu.step()

        assertEquals(0xFFFF.toUShort(), registers.hl)
        assertEquals(0x0001.toUShort(), stackPointer.get())
        assertFalse(registers.f.toFlagsRegister().zero)
        assertFalse(registers.f.toFlagsRegister().subtract)
        assertFalse(registers.f.toFlagsRegister().carry)
        assertFalse(registers.f.toFlagsRegister().halfCarry)
    }

    @Test
    fun load_hl_sp_halfCarry_set() {
        stackPointer.setTo(0xFFFE.toUShort())
        memory[0] = 0xF8.toUByte() // LD HL, SP+e8 opcode
        memory[1] = 0x0F.toUByte() // +15

        cpu.step()

        assertEquals(0x000D.toUShort(), registers.hl)
        assertFalse(registers.f.toFlagsRegister().zero)
        assertFalse(registers.f.toFlagsRegister().subtract)
        assertTrue(registers.f.toFlagsRegister().carry)
        assertTrue(registers.f.toFlagsRegister().halfCarry)
    }

    @Test
    fun addHlBc_halfCarry() {
        registers.hl = 0x0FFF.toUShort()
        registers.bc = 0x0001.toUShort()
        memory[0] = 0x09.toUByte() // ADD HL, BC opcode
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.step()

        assertEquals(0x1000.toUShort(), registers.hl)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
        assertFalse(flags.subtract)
        assertTrue(flags.halfCarry)
        assertFalse(flags.carry)
    }

    @Test
    fun addHlSp_carry() {
        registers.hl = 0xFFFF.toUShort()
        stackPointer.setTo(0x0001.toUShort())
        memory[0] = 0x39.toUByte() // ADD HL, SP opcode
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.step()

        assertEquals(0x0000.toUShort(), registers.hl)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
        assertFalse(flags.subtract)
        assertTrue(flags.halfCarry)
        assertTrue(flags.carry)
    }

    @Test
    fun loadSpHl() {
        registers.hl = 0x2468.toUShort()
        memory[0] = 0xF9.toUByte() // LD SP, HL opcode

        cpu.step()

        assertEquals(0x2468.toUShort(), stackPointer.get())
    }

    @Test
    fun storeSpAtImmediate() {
        stackPointer.setTo(0xBEEF.toUShort())
        memory[0] = 0x08.toUByte() // LD (nn), SP opcode
        memory[1] = 0x00.toUByte() // low byte
        memory[2] = 0xC0.toUByte() // high byte

        cpu.step()

        assertEquals(0xEF.toUByte(), memory[0xC000])
        assertEquals(0xBE.toUByte(), memory[0xC001])
    }

    @Test
    fun storeSpAtImmediate_wrapsAddress() {
        stackPointer.setTo(0x1234.toUShort())
        memory[0] = 0x08.toUByte() // LD (nn), SP opcode
        memory[1] = 0xFF.toUByte() // low byte
        memory[2] = 0xFF.toUByte() // high byte

        cpu.step()

        assertEquals(0x34.toUByte(), memory[0xFFFF])
        assertEquals(0x12.toUByte(), memory[0x0000])
    }

    @Test
    fun jump_hl_setsProgramCounter() {
        registers.hl = 0x2345.toUShort()
        memory[0] = 0xE9.toUByte() // JP (HL) opcode

        cpu.step()

        assertEquals(0x2345.toUShort(), programCounter.get())
    }

    @Test
    fun addWithCarry_carryFalse() {
        cpu.execute(Instruction.AddC(Register8.D))

        assertEquals(
            0x00.toUByte(),
            registers.a,
        )
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun addWithCarry_carryTrue() {
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.AddC(Register8.D))

        assertEquals(
            0x01.toUByte(),
            registers.a,
        )
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun subtractWithCarry_carryFalse() {
        registers.a = 0xFF.toUByte()
        registers.d = 0x0F.toUByte()

        cpu.execute(Instruction.Sbc(Register8.D))

        assertEquals(
            0xF0.toUByte(),
            registers.a,
        )
    }

    @Test
    fun subtractWithCarry_carryTrue() {
        registers.a = 0xFF.toUByte()
        registers.d = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Sbc(Register8.D))

        assertEquals(
            0xEF.toUByte(),
            registers.a,
        )
    }


    @Test
    fun rightRotateAThroughCarry_carryTrue_leastSignificantBit1() {
        registers.a = 0b1.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rra)

        assertEquals(0b10000000.toUByte(), registers.a)
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun rightRotateAThroughCarry_carryTrue_leastSignificantBit0() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rra)

        assertEquals(0b11111000.toUByte(), registers.a)
        assertFalse(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun leftRotateAThroughCarry_carryTrue_mostSignificantBit1() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rla)

        assertEquals(0b11100001.toUByte(), registers.a)
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun leftRotateAThroughCarry_carryTrue_mostSignificantBit0() {
        registers.a = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rla)

        assertEquals(0b00011111.toUByte(), registers.a)
        assertFalse(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun rightRotateA_carryTrue_leastSignificantBit0() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rrca)

        assertEquals(0b01111000.toUByte(), registers.a)
        assertFalse(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun rightRotateA_carryFalse_leastSignificantBit1() {
        registers.a = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rrca)

        assertEquals(0b10000111.toUByte(), registers.a)
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun leftRotateA_carryTrue_mostSignificantBit0() {
        registers.a = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()

        cpu.execute(Instruction.Rlca)

        assertEquals(0b00011110.toUByte(), registers.a)
        assertFalse(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun leftRotateA_carryFalse_mostSignificantBit1() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rlca)

        assertEquals(0b11100001.toUByte(), registers.a)
        assertTrue(registers.f.toFlagsRegister().carry)
    }

    @Test
    fun rightRotateAThroughCarry_clearsZeroSubtractAndHalfCarry() {
        registers.a = 0x01.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = true,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rra)

        assertEquals(
            FlagsRegister(zero = false, subtract = false, halfCarry = false, carry = true),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun leftRotateAThroughCarry_clearsZeroSubtractAndHalfCarry() {
        registers.a = 0x80.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = true,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rla)

        assertEquals(
            FlagsRegister(zero = false, subtract = false, halfCarry = false, carry = true),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun rightRotateA_clearsZeroSubtractAndHalfCarry() {
        registers.a = 0x01.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = true,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rrca)

        assertEquals(
            FlagsRegister(zero = false, subtract = false, halfCarry = false, carry = true),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun leftRotateA_clearsZeroSubtractAndHalfCarry() {
        registers.a = 0x80.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = true,
            halfCarry = true,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Rlca)

        assertEquals(
            FlagsRegister(zero = false, subtract = false, halfCarry = false, carry = true),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun cpl() {
        registers.a = 0xF0.toUByte()
        memory[0] = 0x2F.toUByte() // CPL opcode

        cpu.step()

        assertEquals(0x0F.toUByte(), registers.a)
    }

    @Test
    fun cpl_setsSubtractAndHalfCarryAndKeepsOtherFlags() {
        registers.a = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = true,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()
        memory[0] = 0x2F.toUByte() // CPL opcode

        cpu.step()

        assertEquals(
            FlagsRegister(zero = true, subtract = true, halfCarry = true, carry = true),
            registers.f.toFlagsRegister(),
        )
    }

    @Test
    fun scf() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(
            carry = false,
            subtract = true,
            halfCarry = true,
        ).toUByte()
        memory[0] = 0x37.toUByte() // SCF opcode

        cpu.step()

        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
        assertFalse(flags.subtract)
        assertFalse(flags.halfCarry)
    }

    @Test
    fun ccf() {
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(
            carry = true,
            subtract = true,
            halfCarry = true,
        ).toUByte()
        memory[0] = 0x3F.toUByte() // CCF opcode

        cpu.step()

        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
        assertFalse(flags.subtract)
        assertFalse(flags.halfCarry)
    }

    @Test
    fun bit_bitSet() {
        registers.d = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(
            Instruction.Bit(
                index = 3,
                target = Register8.D,
            )
        )

        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
        assertFalse(flags.subtract)
        assertTrue(flags.halfCarry)
    }

    @Test
    fun bit_bitNotSet() {
        registers.e = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(
            Instruction.Bit(
                index = 3,
                target = Register8.E,
            )
        )

        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.zero)
        assertFalse(flags.subtract)
        assertTrue(flags.halfCarry)
    }

    @Test
    fun bit_incorrectBitCheckBug() {
        registers.e = 0b10001111.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(
            Instruction.Bit(
                index = 3,
                target = Register8.E,
            )
        )

        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.zero)
        assertFalse(flags.subtract)
        assertTrue(flags.halfCarry)
    }

    @Test
    fun reset() {
        registers.c = 0xFF.toUByte()

        cpu.execute(Instruction.Res(index = 7, Register8.C))
        cpu.execute(Instruction.Res(index = 2, Register8.C))

        assertEquals(0b01111011.toUByte(), registers.c)
    }

    @Test
    fun set() {
        registers.e = 0xF0.toUByte()

        cpu.execute(Instruction.Set(index = 0, Register8.E))
        cpu.execute(Instruction.Set(index = 6, Register8.E))

        assertEquals(0b11110001.toUByte(), registers.e)
    }

    @Test
    fun shiftRightLogically_leastSignificantBit1() {
        registers.b = 0x0F.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Srl(Register8.B))

        assertEquals(0b00000111.toUByte(), registers.b)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun shiftRightLogically_leastSignificantBit0() {
        registers.b = 0xF0.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Srl(Register8.B))

        assertEquals(0b01111000.toUByte(), registers.b)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun shiftRightLogically_clearsSubtractAndHalfCarry() {
        registers.b = 0x02.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = true,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Srl(Register8.B))

        assertEquals(FlagsRegisterFixtures.FLAGS_NOT_SET, registers.f.toFlagsRegister())
    }

    @Test
    fun shiftRightLogically_shiftsToZero() {
        registers.b = 0b1.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()

        cpu.execute(Instruction.Srl(Register8.B))

        assertEquals(0b0.toUByte(), registers.b)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun rotateRight_carryFalse_leastSignificantBit1() {
        registers.c = 0x0F.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rr(Register8.C))

        assertEquals(0b00000111.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun rotateRight_carryTrue_leastSignificantBit0() {
        registers.c = 0xF0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(carry = true).toUByte()

        cpu.execute(Instruction.Rr(Register8.C))

        assertEquals(0b11111000.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun rotateRight_rotatesToZero() {
        registers.c = 0b1.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rr(Register8.C))

        assertEquals(0b0.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun rotateLeft_carryFalse_mostSignificantBit1() {
        registers.c = 0xF0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rl(Register8.C))

        assertEquals(0b11100000.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun rotateLeft_carryTrue_mostSignificantBit0() {
        registers.c = 0x0F.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(carry = true).toUByte()

        cpu.execute(Instruction.Rl(Register8.C))

        assertEquals(0b00011111.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun rotateLeft_rotatesToZero() {
        registers.c = 0b10000000.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rl(Register8.C))

        assertEquals(0b0.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun rotateRightCircularly_leastSignificantBit1() {
        registers.c = 0x0F.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rrc(Register8.C))

        assertEquals(0b10000111.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun rotateRightCircularly_leastSignificantBit0() {
        registers.c = 0xF0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(carry = true).toUByte()

        cpu.execute(Instruction.Rrc(Register8.C))

        assertEquals(0b01111000.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun rotateRightCircularly_rotatesToZero() {
        registers.c = 0b0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rrc(Register8.C))

        assertEquals(0b0.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun rotateLeftCircularly_mostSignificantBit1() {
        registers.c = 0xF0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rlc(Register8.C))

        assertEquals(0b11100001.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun rotateLeftCircularly_mostSignificantBit0() {
        registers.c = 0x0F.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.copy(carry = true).toUByte()

        cpu.execute(Instruction.Rlc(Register8.C))

        assertEquals(0b00011110.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun rotateLeftCircularly_rotatesToZero() {
        registers.c = 0b0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Rlc(Register8.C))

        assertEquals(0b0.toUByte(), registers.c)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun shiftRightArithmetically_leastSignificantBit0_signBit1() {
        registers.d = 0b10010100.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sra(Register8.D))

        assertEquals(0b11001010.toUByte(), registers.d)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun shiftRightArithmetically_leastSignificantBit1_signBit0() {
        registers.d = 0b00010101.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sra(Register8.D))

        assertEquals(0b00001010.toUByte(), registers.d)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun shiftRightArithmetically_shiftsToZero() {
        registers.d = 0b00000001.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sra(Register8.D))

        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun shiftLeftArithmetically_mostSignificantBit0() {
        registers.b = 0x0F.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sla(Register8.B))

        assertEquals(0b00011110.toUByte(), registers.b)
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
    }

    @Test
    fun shiftLeftArithmetically_mostSignificantBit1() {
        registers.b = 0xF0.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sla(Register8.B))

        assertEquals(0b11100000.toUByte(), registers.b)
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
    }

    @Test
    fun shiftLeftArithmetically_shiftsToZero() {
        registers.b = 0b100000000.toUByte()
        registers.f = FlagsRegisterFixtures.FLAGS_NOT_SET.toUByte()

        cpu.execute(Instruction.Sla(Register8.B))

        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.zero)
    }

    @Test
    fun swap() {
        registers.a = 0x0F.toUByte()
        registers.b = 0xF0.toUByte()
        registers.c = 0b01010010.toUByte()

        cpu.execute(Instruction.Swap(Register8.A))
        cpu.execute(Instruction.Swap(Register8.B))
        cpu.execute(Instruction.Swap(Register8.C))

        assertEquals(0xF0.toUByte(), registers.a)
        assertEquals(0x0F.toUByte(), registers.b)
        assertEquals(0b00100101.toUByte(), registers.c)
    }

    @Test
    fun daa_noAdjustmentsNeeded() {
        registers.a = 0x45.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = false,
        ).toUByte()
        memory[0] = 0x27.toUByte() // DAA opcode

        cpu.step()

        assertEquals(0x45.toUByte(), registers.a) // No adjustments needed
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
        assertFalse(flags.halfCarry)
        assertFalse(flags.zero)
    }

    @Test
    fun daa_adjustForLowerNibble() {
        registers.a = 0x0A.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = true,
            carry = false,
        ).toUByte()
        memory[0] = 0x27.toUByte() // DAA opcode

        cpu.step()

        assertEquals(0x10.toUByte(), registers.a) // Adjusted for lower nibble
        val flags = registers.f.toFlagsRegister()
        assertFalse(flags.carry)
        assertFalse(flags.halfCarry)
        assertFalse(flags.zero)
    }

    @Test
    fun daa_adjustForUpperNibble() {
        registers.a = 0x9A.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = false,
            carry = true,
        ).toUByte()
        memory[0] = 0x27.toUByte() // DAA opcode

        cpu.step()

        assertEquals(0x00.toUByte(), registers.a) // Adjusted for upper nibble
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
        assertTrue(flags.zero)
        assertFalse(flags.halfCarry)
    }

    @Test
    fun daa_adjustForBothNibbles() {
        registers.a = 0x9A.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = false,
            halfCarry = true,
            carry = true,
        ).toUByte()
        memory[0] = 0x27.toUByte() // DAA opcode

        cpu.step()

        assertEquals(0x00.toUByte(), registers.a) // Adjusted for both nibbles
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
        assertTrue(flags.zero)
        assertFalse(flags.halfCarry)
    }

    @Test
    fun daa_subtractionMode() {
        registers.a = 0x66.toUByte()
        registers.f = FlagsRegister(
            zero = false,
            subtract = true,
            halfCarry = true,
            carry = true,
        ).toUByte()
        memory[0] = 0x27.toUByte() // DAA opcode

        cpu.step()

        assertEquals(0x00.toUByte(), registers.a) // Adjusted in subtraction mode
        val flags = registers.f.toFlagsRegister()
        assertTrue(flags.carry)
        assertTrue(flags.zero)
        assertFalse(flags.halfCarry)
    }

    @Test
    fun halt_stopsExecution() {
        memory[0] = 0x76.toUByte() // HALT opcode

        cpu.step()
        cpu.step()
        cpu.step()

        assertEquals(0x01.toUShort(), programCounter.get())
    }

    @Test
    fun halt_stopsExecutionUntilInterrupt() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0x76.toUByte() // HALT opcode
        memory[2] = 0x00.toUByte() // NOP opcode

        cpu.step()
        cpu.step()
        assertEquals(0x02.toUShort(), programCounter.get())
        cpu.step()
        assertEquals(0x02.toUShort(), programCounter.get())

        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()

        // PC jumps to V-Blank handler
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun disableInterrupts() {
        memory[0] = 0xF3.toUByte() // DI opcode
        memory[1] = 0x76.toUByte() // HALT opcode
        memory[2] = 0x00.toUByte() // NOP opcode

        cpu.step()

        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()

        assertEquals(0x2.toUShort(), programCounter.get())
    }

    @Test
    fun enableInterrupts() {
        memory[0] = 0xF3.toUByte() // DI opcode
        memory[1] = 0xFB.toUByte() // EI opcode
        memory[2] = 0x00.toUByte() // NOP opcode

        // disable interrupts
        cpu.step()
        // V-Blank interrupt
        memoryBus.setInterruptFlagBit(0, true)
        memoryBus.setInterruptEnableBit(0, true)

        // enable interrupts
        cpu.step()
        assertEquals(0x2.toUShort(), programCounter.get())

        // the instruction after EI runs before interrupts are enabled
        cpu.step()
        assertEquals(0x3.toUShort(), programCounter.get())

        // PC jumps to V-Blank handler
        cpu.step()
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun interrupt_servicesHighestPriorityInterrupt() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0x00.toUByte() // NOP opcode
        cpu.step()
        // Timer interrupt
        memoryBus.setInterruptFlagBit(2, true)
        memoryBus.setInterruptEnableBit(2, true)
        // V-Blank interrupt (higher priority)
        memoryBus.setInterruptFlagBit(0, true)
        memoryBus.setInterruptEnableBit(0, true)
        // the instruction after EI runs before interrupts are enabled
        cpu.step()
        assertEquals(0x02.toUShort(), programCounter.get())

        cpu.step()

        // PC jumps to V-Blank handler
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun interrupt_notServicedUntilEnableInterrupts() {
        memory[0] = 0x00.toUByte() // NOP opcode
        memory[1] = 0xFB.toUByte() // EI opcode
        memory[2] = 0x00.toUByte() // NOP opcode
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)

        // interrupts start disabled, so the NOP runs
        cpu.step()
        assertEquals(0x01.toUShort(), programCounter.get())

        // enable interrupts
        cpu.step()
        // the instruction after EI runs before interrupts are enabled
        cpu.step()
        assertEquals(0x03.toUShort(), programCounter.get())
        // PC jumps to V-Blank handler
        cpu.step()
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun enableInterrupts_pendingInterruptNotTakenBeforeNextInstruction() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0x00.toUByte() // NOP opcode
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()

        cpu.step()

        // the NOP after EI ran instead of the V-Blank handler
        assertEquals(0x02.toUShort(), programCounter.get())
    }

    @Test
    fun enableInterrupts_pendingInterruptTakenAfterNextInstruction() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0x00.toUByte() // NOP opcode
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()
        cpu.step()

        cpu.step()

        // PC jumps to V-Blank handler
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun enableThenDisableInterrupts_takesNoInterrupt() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0xF3.toUByte() // DI opcode
        memory[2] = 0x00.toUByte() // NOP opcode
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()
        cpu.step()

        cpu.step()

        // the NOP ran instead of the V-Blank handler
        assertEquals(0x03.toUShort(), programCounter.get())
    }

    @Test
    fun enableInterruptsTwice_enablesAfterTheSecond() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0xFB.toUByte() // EI opcode
        memory[2] = 0x00.toUByte() // NOP opcode
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        cpu.step()
        cpu.step()

        cpu.step()

        // PC jumps to V-Blank handler
        assertEquals(0x40.toUShort(), programCounter.get())
    }

    @Test
    fun interruptDispatch_cancelsPendingEnableInterrupts() {
        memory[0] = 0xFB.toUByte() // EI opcode
        memory[1] = 0x00.toUByte() // NOP opcode
        memory[2] = 0xFB.toUByte() // EI opcode, while interrupts are already enabled
        memory[0x40] = 0x00.toUByte() // NOP in the V-Blank handler
        memory[0x41] = 0x00.toUByte() // NOP in the V-Blank handler
        cpu.step()
        cpu.step()
        cpu.step()
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)
        memoryBus.setInterruptFlagBit(2, true) // Timer interrupt
        memoryBus.setInterruptEnableBit(2, true)
        cpu.step() // dispatch to the V-Blank handler
        cpu.step() // first NOP of the handler

        cpu.step()

        // the handler keeps running instead of nesting the Timer interrupt
        assertEquals(0x42.toUShort(), programCounter.get())
    }

    @Test
    fun reti_enablesInterruptsAndReturns() {
        memory[0] = 0xF3.toUByte() // DI opcode
        memory[1] = 0x00.toUByte() // NOP opcode
        memory[2] = 0xD9.toUByte() // RETI opcode
        memory[3] = 0x00.toUByte() // NOP opcode
        memory[0x1234] = 0x00.toUByte() // NOP opcode at interrupt handler
        memory[0xFFFD] = 0x34.toUByte()
        memory[0xFFFE] = 0x12.toUByte()
        stackPointer.setTo(0xFFFD.toUShort())

        // disable interrupts
        cpu.step()
        memoryBus.setInterruptFlagBit(0, true) // V-Blank interrupt
        memoryBus.setInterruptEnableBit(0, true)

        // interrupt is not serviced because interrupts are disabled
        cpu.step()

        // return from subroutine + enabling interrupts
        cpu.step()
        assertEquals(0x1234.toUShort(), programCounter.get())

        // interrupts are now enabled
        cpu.step()
        // PC jumps to V-Blank handler
        assertEquals(0x40.toUShort(), programCounter.get())
    }
}
