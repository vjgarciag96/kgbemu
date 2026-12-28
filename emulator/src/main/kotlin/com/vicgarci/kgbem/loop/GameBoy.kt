package com.vicgarci.kgbem.loop

import com.vicgarci.kgbem.cpu.CPU
import com.vicgarci.kgbem.cpu.MemoryBus
import com.vicgarci.kgbem.ppu.FrameListener

/**
 * A DMG with a cartridge inserted, in the state the boot ROM leaves, run one frame at a time by
 * [runFrame]. Frames the PPU completes go to [frameListener].
 */
class GameBoy private constructor(
    private val cpu: CPU,
) {

    /** T-cycles the last [runFrame] ran past its end, as instructions are not split. */
    private var extraTCycles = 0

    /**
     * Runs for the length of one LCD frame. The time is counted in T-cycles rather than in frames
     * from the PPU, so this also returns while the LCD is off and no frame arrives.
     *
     * @throws IllegalStateException when the CPU reaches an opcode that does not exist.
     */
    fun runFrame() {
        var tCycles = extraTCycles
        while (tCycles < T_CYCLES_PER_FRAME) {
            tCycles += cpu.step()
        }
        extraTCycles = tCycles - T_CYCLES_PER_FRAME
    }

    companion object {
        /** 154 lines of 456 T-cycles. */
        const val T_CYCLES_PER_FRAME = 70_224
        const val T_CYCLES_PER_SECOND = 4_194_304

        /**
         * Inserts the cartridge in [rom].
         *
         * @throws IllegalArgumentException for unsupported or inconsistent cartridge headers.
         */
        fun withRom(rom: ByteArray, frameListener: FrameListener): GameBoy {
            val memoryBus = MemoryBus(frameListener = frameListener)
            memoryBus.loadRom(rom)
            return GameBoy(CPU.postBoot(memoryBus))
        }
    }
}
