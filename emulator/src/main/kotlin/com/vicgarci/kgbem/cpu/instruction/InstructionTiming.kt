package com.vicgarci.kgbem.cpu.instruction

import com.vicgarci.kgbem.cpu.Data8
import com.vicgarci.kgbem.cpu.Instruction
import com.vicgarci.kgbem.cpu.JumpCondition
import com.vicgarci.kgbem.cpu.MemoryAtData16
import com.vicgarci.kgbem.cpu.MemoryAtHighC
import com.vicgarci.kgbem.cpu.MemoryAtHighData8
import com.vicgarci.kgbem.cpu.MemoryAtHl
import com.vicgarci.kgbem.cpu.MemoryAtRegister16
import com.vicgarci.kgbem.cpu.Operand8
import com.vicgarci.kgbem.cpu.Register16
import com.vicgarci.kgbem.cpu.Register8

private const val T_CYCLES_PER_M_CYCLE = 4

/**
 * T-cycles taken by this instruction; [branchTaken] only matters for conditional JR/JP/CALL/RET.
 */
internal fun Instruction.tCycles(branchTaken: Boolean): Int {
    val mCycles = when (this) {
        is Instruction.Arithmetic16Instruction -> arithmetic16MCycles()
        is Instruction.ArithmeticLogic8Instruction -> arithmeticLogic8MCycles()
        is Instruction.IncDecInstruction -> incDecMCycles()
        is Instruction.FlagInstruction -> 1
        is Instruction.BitInstruction -> bitMCycles()
        is Instruction.LoadInstruction -> loadMCycles()
        is Instruction.ControlFlowInstruction -> controlFlowMCycles(branchTaken)
        is Instruction.StackInstruction -> stackMCycles()
        is Instruction.CpuControlInstruction -> 1
    }
    return mCycles * T_CYCLES_PER_M_CYCLE
}

private fun Instruction.Arithmetic16Instruction.arithmetic16MCycles(): Int {
    return when (this) {
        is Instruction.AddHl -> 2
        Instruction.AddSp -> 4
    }
}

private fun Instruction.ArithmeticLogic8Instruction.arithmeticLogic8MCycles(): Int {
    val operand = when (this) {
        is Instruction.Add -> target
        is Instruction.AddC -> target
        is Instruction.Sub -> target
        is Instruction.Sbc -> target
        is Instruction.And -> target
        is Instruction.Or -> target
        is Instruction.Xor -> target
        is Instruction.Cp -> target
    }
    return 1 + operand.accessMCycles()
}

private fun Instruction.IncDecInstruction.incDecMCycles(): Int {
    val target = when (this) {
        is Instruction.Inc -> target
        is Instruction.Dec -> target
    }
    return when (target) {
        is Register16 -> 2
        is Operand8 -> 1 + target.readModifyWriteMCycles()
    }
}

private fun Instruction.BitInstruction.bitMCycles(): Int {
    // CB-prefixed instructions take one M-cycle for the prefix and one for the opcode.
    val prefixed = 2
    return when (this) {
        Instruction.Rra, Instruction.Rla, Instruction.Rrca, Instruction.Rlca -> 1
        is Instruction.Bit -> prefixed + target.accessMCycles()
        is Instruction.Res -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Set -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Rr -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Rrc -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Rl -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Rlc -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Srl -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Sra -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Sla -> prefixed + target.readModifyWriteMCycles()
        is Instruction.Swap -> prefixed + target.readModifyWriteMCycles()
    }
}

private fun Instruction.LoadInstruction.loadMCycles(): Int {
    return when (this) {
        is Instruction.Ld8 -> 1 + source.accessMCycles() + target.accessMCycles()
        is Instruction.Ld16 -> 3
        Instruction.LdIncHLA, Instruction.LdIncAHL, Instruction.LdDecHLA, Instruction.LdDecAHL -> 2
        Instruction.LdHlSpOffset -> 3
        Instruction.LdSpHl -> 2
        Instruction.LdMemoryAtData16Sp -> 5
    }
}

private fun Instruction.ControlFlowInstruction.controlFlowMCycles(branchTaken: Boolean): Int {
    return when (this) {
        is Instruction.Jr -> if (branchTaken) 3 else 2
        is Instruction.Jp -> if (branchTaken) 4 else 3
        is Instruction.Call -> if (branchTaken) 6 else 3
        // Unconditional RET skips the condition check, so it is one M-cycle faster than RET cc.
        is Instruction.Ret -> when {
            condition == JumpCondition.ALWAYS -> 4
            branchTaken -> 5
            else -> 2
        }
        Instruction.JpHl -> 1
        Instruction.RetI -> 4
        is Instruction.Rst -> 4
    }
}

private fun Instruction.StackInstruction.stackMCycles(): Int {
    return when (this) {
        is Instruction.Pop -> 3
        is Instruction.Push -> 4
    }
}

/**
 * M-cycles to read or write this operand once, beyond the opcode fetch: immediate bytes fetched
 * plus one memory access.
 */
private fun Operand8.accessMCycles(): Int {
    return when (this) {
        is Register8 -> 0
        Data8 -> 1
        MemoryAtHl, is MemoryAtRegister16, MemoryAtHighC -> 1
        MemoryAtHighData8 -> 2
        MemoryAtData16 -> 3
    }
}

/**
 * M-cycles to read this operand and write it back, beyond the opcode fetch.
 */
private fun Operand8.readModifyWriteMCycles(): Int {
    return when (this) {
        is Register8 -> 0
        Data8 -> error("Cannot write to Data8 operand")
        MemoryAtHl, is MemoryAtRegister16, MemoryAtHighC, MemoryAtHighData8, MemoryAtData16 ->
            accessMCycles() + 1
    }
}
