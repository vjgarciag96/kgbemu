package com.vicgarci.kgbem.cpu.instruction

import com.vicgarci.kgbem.cpu.Instruction
import com.vicgarci.kgbem.cpu.JumpCondition
import com.vicgarci.kgbem.cpu.Register16

/** Executes [instruction] and returns whether its branch was taken. */
internal fun CPUInstructionScope.executeControlFlow(
    instruction: Instruction.ControlFlowInstruction,
): Boolean {
    return when (instruction) {
        is Instruction.Jp -> jump(instruction.condition)
        Instruction.JpHl -> {
            jumpHl()
            true
        }
        is Instruction.Jr -> jumpRelative(instruction.condition)
        is Instruction.Call -> call(instruction.condition)
        is Instruction.Ret -> ret(instruction.condition)
        Instruction.RetI -> {
            returnAndEnableInterrupts()
            true
        }
        is Instruction.Rst -> {
            rst(instruction.address)
            true
        }
    }
}

private fun CPUInstructionScope.jump(condition: JumpCondition): Boolean {
    val shouldJump = shouldJump(condition)
    if (shouldJump) {
        val address = readImmediate16()
        writeProgramCounter(address)
    } else {
        // Consume the 16-bit immediate jump address.
        increaseProgramCounter(stepSize = 2)
    }
    return shouldJump
}

private fun CPUInstructionScope.jumpRelative(condition: JumpCondition): Boolean {
    val shouldJump = shouldJump(condition)
    if (shouldJump) {
        val offset = readImmediate8()
        increaseProgramCounter(stepSize = offset.toByte().toInt())
    } else {
        // Consume the 8-bit relative offset.
        increaseProgramCounter(stepSize = 1)
    }
    return shouldJump
}

private fun CPUInstructionScope.jumpHl() {
    writeProgramCounter(readRegister16(Register16.HL))
}

private fun CPUInstructionScope.call(condition: JumpCondition): Boolean {
    val shouldJump = shouldJump(condition)
    if (shouldJump) {
        val address = readImmediate16()
        pushProgramCounterToStack()
        writeProgramCounter(address)
    } else {
        // Consume the 16-bit call target when branch is not taken.
        increaseProgramCounter(stepSize = 2)
    }
    return shouldJump
}

private fun CPUInstructionScope.ret(condition: JumpCondition): Boolean {
    val shouldJump = shouldJump(condition)
    if (shouldJump) {
        returnFromSubroutine()
    }
    return shouldJump
}

private fun CPUInstructionScope.returnAndEnableInterrupts() {
    returnFromSubroutine()
    enableGlobalInterrupts()
}

private fun CPUInstructionScope.rst(address: UByte) {
    pushProgramCounterToStack()
    writeProgramCounter(address.toUShort())
}
