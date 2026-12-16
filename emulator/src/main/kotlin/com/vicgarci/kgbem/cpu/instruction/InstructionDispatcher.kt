package com.vicgarci.kgbem.cpu.instruction

import com.vicgarci.kgbem.cpu.Instruction

/** Executes [instruction] and returns the T-cycles it took. */
internal fun CPUInstructionScope.execute(instruction: Instruction): Int {
    when (instruction) {
        is Instruction.Arithmetic16Instruction -> executeArithmetic16(instruction)
        is Instruction.ArithmeticLogic8Instruction -> executeArithmeticLogic8(instruction)
        is Instruction.IncDecInstruction -> executeIncDec(instruction)
        is Instruction.FlagInstruction -> executeFlagOps(instruction)
        is Instruction.BitInstruction -> executeBitOps(instruction)
        is Instruction.LoadInstruction -> executeLoad(instruction)
        is Instruction.ControlFlowInstruction -> {
            val branchTaken = executeControlFlow(instruction)
            return instruction.tCycles(branchTaken)
        }
        is Instruction.StackInstruction -> executeStack(instruction)
        is Instruction.CpuControlInstruction -> executeCpuControl(instruction)
    }
    return instruction.tCycles(branchTaken = false)
}
