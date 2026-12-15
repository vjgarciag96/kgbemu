package com.vicgarci.kgbem.cpu

sealed interface Instruction {

    data class Add(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    data class AddHl(
        val target: Register16,
    ) : Arithmetic16Instruction

    /**
     * Add with carry
     */
    data class AddC(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    data class Sub(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    /**
     * Subtract with carry
     */
    data class Sbc(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    data class And(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    data class Or(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    data class Xor(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    /**
     * Compare (like subtract, but discarding the result and only setting the flags)
     */
    data class Cp(
        val target: Operand8,
    ) : ArithmeticLogic8Instruction

    /**
     * Does not perform a full arithmetic operation with carry propagation (i.e., carry flag
     * mustn't change).
     */
    data class Inc(
        val target: IncDecTarget,
    ) : IncDecInstruction

    /**
     * Does not perform a full arithmetic operation with carry propagation (i.e., carry flag
     * mustn't change).
     */
    data class Dec(
        val target: IncDecTarget,
    ) : IncDecInstruction

    /**
     * Complement carry flag.
     *
     * Changes subtract and half carry flags to false, and inverts the carry flag.
     */
    data object Ccf : FlagInstruction

    /**
     * Set carry flag.
     *
     * Changes subtract and half carry flags to false, and sets the carry flag to true.
     */
    data object Scf : FlagInstruction

    /**
     * Right-rotate the A register through carry (i.e., carry becomes most significant bit of A,
     * least significant bit of A becomes carry).
     *
     * Zero flag, subtract, and half carry are set to false. Carry is set according to result.
     */
    data object Rra : BitInstruction

    /**
     * Rotate register [target] right, through carry (i.e., carry becomes most significant bit of
     * register, least significant bit of register becomes carry)
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Rr(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Rotate register [target] right circularly (i.e., least significant bit wraps around to most
     * significant bit, and becomes the new carry).
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Rrc(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Left-rotate the A register through carry (i.e., carry becomes least significant bit of A,
     * most significant bit of A becomes carry).
     *
     * Zero flag, subtract, and half carry are set to false. Carry is set according to result.
     */
    data object Rla : BitInstruction

    /**
     * Rotate register [target] left, through carry (i.e., carry becomes least significant bit of
     * register, most significant bit of register becomes carry)
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Rl(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Rotate register [target] left circularly (i.e., most significant bit wraps around to least
     * significant bit, and becomes the new carry).
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Rlc(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Right-rotate the A register (i.e., least significant bit becomes most significant and is
     * also copied into the carry flag).
     */
    data object Rrca : BitInstruction

    /**
     * Left-rotate the A register (i.e., most significant bit becomes least significant and is
     * also copied into the carry flag).
     */
    data object Rlca : BitInstruction

    /**
     * Toggle every bit of the register A.
     */
    data object Cpl : FlagInstruction

    /**
     * Test bit [index] in register [target], set the zero flag if bit not set.
     *
     * @param index position of the bit to test in [target]. From 0 to 7.
     * 0 is the least significant bit, 7 the most.
     */
    data class Bit(
        val index: Int,
        val target: Operand8,
    ) : BitInstruction {

        init {
            require(index in 0..7)
        }
    }

    /**
     * Set bit [index] in register [target] to 0.
     *
     * @param index position of the bit to test in [target]. From 0 to 7.
     * 0 is the least significant bit, 7 the most.
     */
    data class Res(
        val index: Int,
        val target: Operand8,
    ) : BitInstruction {

        init {
            require(index in 0..7)
        }
    }

    /**
     * Set bit [index] in register [target] to 1.
     *
     * @param index position of the bit to test in [target]. From 0 to 7.
     * 0 is the least significant bit, 7 the most.
     */
    data class Set(
        val index: Int,
        val target: Operand8,
    ) : BitInstruction {

        init {
            require(index in 0..7)
        }
    }

    /**
     * Shift right logically register [target].
     */
    data class Srl(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Shift right arithmetically register [target].
     *
     * Most significant bit (sign bit) is preserved, rest is shifted.
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Sra(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Shift left arithmetically register [target].
     *
     * Most significant bit moves into carry flag, least significant bit becomes zero.
     *
     * Zero and carry flags are set according to result. Subtract and half carry are set to false.
     */
    data class Sla(
        val target: Operand8,
    ) : BitInstruction

    /**
     * Switch upper and lower nibble (most and least significant 4 bits) of a specific register.
     */
    data class Swap(
        val target: Operand8,
    ) : BitInstruction

    data object Nop : CpuControlInstruction

    /**
     * Jump to a particular address dependent on one [condition]. The address to jump to is
     * located in the 2 bytes following the instruction identifier.
     */
    data class Jp(
        val condition: JumpCondition,
    ) : ControlFlowInstruction

    /**
     * Jump to address contained in HL.
     */
    data object JpHl : ControlFlowInstruction

    data class Ld8(
        val source: Operand8,
        val target: Operand8,
    ) : LoadInstruction

    /**
     * Load a 16-bit value from immediate memory into a 16-bit register [target].
     */
    data class Ld16(
        val target: Register16,
    ) : LoadInstruction

    /**
     * Load the value of register A into the memory address pointed by HL, then increment HL.
     */
    data object LdIncHLA: LoadInstruction

    /**
     * Load the value of the memory address pointed by HL into register A, then increment HL.
     */
    data object LdIncAHL: LoadInstruction
    /**
     * Load the value of register A into the memory address pointed by HL, then decrement HL.
     */
    data object LdDecHLA: LoadInstruction
    /**
     * Load the value of the memory address pointed by HL into register A, then decrement HL.
     */
    data object LdDecAHL: LoadInstruction

    /**
     * Pop a value from the stack into a 16-bit register [target].
     */
    data class Pop(
        val target: Register16,
    ) : StackInstruction

    /**
     * Push a value from a 16-bit register [target] onto the stack.
     */
    data class Push(
        val target: Register16,
    ) : StackInstruction

    data class Call(
        val condition: JumpCondition,
    ) : ControlFlowInstruction

    data class Ret(
        val condition: JumpCondition,
    ) : ControlFlowInstruction

    data class Jr(
        val condition: JumpCondition,
    ) : ControlFlowInstruction

    data class Rst(
        val address: UByte,
    ) : ControlFlowInstruction

    /**
     * Decimal adjust register A for BCD addition/subtraction. BCD = Binary-Coded Decimal, a form
     * of number representation where each nibble (4 bits) represents a decimal digit (0-9).
     *
     * For more information, see: https://en.wikipedia.org/wiki/Binary-coded_decimal
     */
    data object Daa : FlagInstruction

    /**
     * Halt the CPU until an interrupt occurs.
     */
    data object Halt : CpuControlInstruction
    /**
     * Stop the CPU (used for low-power mode).
     */
    data object Stop : CpuControlInstruction
    data object DisableInterrupts : CpuControlInstruction
    data object EnableInterrupts : CpuControlInstruction

    /**
     * Return from a subroutine and enable interrupts.
     */
    data object RetI : ControlFlowInstruction

    /**
     * Add signed 8-bit immediate (e8) to SP.
     */
    data object AddSp : Arithmetic16Instruction

    sealed interface Arithmetic16Instruction : Instruction
    sealed interface ArithmeticLogic8Instruction : Instruction
    sealed interface IncDecInstruction : Instruction
    sealed interface FlagInstruction : Instruction
    sealed interface BitInstruction : Instruction
    sealed interface LoadInstruction : Instruction
    sealed interface ControlFlowInstruction : Instruction
    sealed interface StackInstruction : Instruction
    sealed interface CpuControlInstruction : Instruction

    /**
     * Load HL with SP plus signed 8-bit immediate (e8).
     */
    data object LdHlSpOffset : LoadInstruction

    /**
     * Load SP with HL.
     */
    data object LdSpHl : LoadInstruction

    /**
     * Store SP at the 16-bit immediate address (nn), low byte first.
     */
    data object LdMemoryAtData16Sp : LoadInstruction
}
