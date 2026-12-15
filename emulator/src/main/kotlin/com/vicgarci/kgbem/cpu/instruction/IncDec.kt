package com.vicgarci.kgbem.cpu.instruction

import com.vicgarci.kgbem.cpu.FlagsRegister.Companion.toFlagsRegister
import com.vicgarci.kgbem.cpu.FlagsRegister.Companion.toUByte
import com.vicgarci.kgbem.cpu.Instruction
import com.vicgarci.kgbem.cpu.Data16
import com.vicgarci.kgbem.cpu.Operand
import com.vicgarci.kgbem.cpu.Operand8
import com.vicgarci.kgbem.cpu.Register16
import com.vicgarci.kgbem.cpu.overflowAdd
import com.vicgarci.kgbem.cpu.sub

internal fun CPUInstructionScope.executeIncDec(instruction: Instruction.IncDecInstruction) {
    when (instruction) {
        is Instruction.Inc -> inc(instruction.target)
        is Instruction.Dec -> dec(instruction.target)
    }
}

private fun CPUInstructionScope.inc(target: Operand) {
    when (target) {
        is Register16 -> inc16(target)
        is Operand8 -> inc8(target)
        Data16 -> error("Cannot increment Data16 operand")
    }
}

private fun CPUInstructionScope.dec(target: Operand) {
    when (target) {
        is Register16 -> dec16(target)
        is Operand8 -> dec8(target)
        Data16 -> error("Cannot decrement Data16 operand")
    }
}

private fun CPUInstructionScope.inc8(target: Operand8) {
    val value = readOperand8(target)
    val (sum, _, halfCarry) = overflowAdd(value, 0x1.toUByte())
    val updated = sum.toUByte()
    writeOperand8(target, updated)

    val flags = readFlagsRegister().toFlagsRegister().copy(
        zero = sum == 0.toUShort(),
        subtract = false,
        halfCarry = halfCarry,
    )
    writeFlagsRegister(flags.toUByte())
}

private fun CPUInstructionScope.dec8(target: Operand8) {
    val value = readOperand8(target)
    val (result, halfBorrow, _) = sub(value, 0x1.toUByte())
    val updated = result.toUByte()
    writeOperand8(target, updated)

    val flags = readFlagsRegister().toFlagsRegister().copy(
        zero = result == 0x0.toUShort(),
        subtract = true,
        halfCarry = halfBorrow,
    )
    writeFlagsRegister(flags.toUByte())
}

private fun CPUInstructionScope.inc16(target: Register16) {
    val value = readRegister16(target)
    writeRegister16(target, (value.toInt() + 1).toUShort())
}

private fun CPUInstructionScope.dec16(target: Register16) {
    val value = readRegister16(target)
    writeRegister16(target, (value.toInt() - 1).toUShort())
}
