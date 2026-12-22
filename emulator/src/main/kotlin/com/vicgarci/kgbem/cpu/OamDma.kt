package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.ppu.Oam

/**
 * OAM DMA, register 0xFF46: writing a page number copies the 160 bytes from the start of that page
 * to [oam], which stays blocked until the transfer ends. [readSource] reads the memory map.
 *
 * The bytes are copied at once, as nothing can see OAM before the end. On hardware the CPU also
 * reads wrong bytes from most other memory meanwhile; games avoid that, so it is not modelled.
 */
internal class OamDma(
    private val oam: Oam,
    private val readSource: (Int) -> UByte,
) {

    private var page = 0xFF

    /** Whether the next [tick] still belongs to the instruction that wrote the register. */
    private var writingInstruction = false
    private var remainingTCycles = 0

    /** The last value written, during a transfer too. */
    fun read(address: Int): UByte {
        check(address in ADDRESSES) { "Not the OAM DMA register: $address" }
        return page.toUByte()
    }

    /** Starts a transfer from page [value], replacing any that is running. */
    fun write(address: Int, value: UByte) {
        check(address in ADDRESSES) { "Not the OAM DMA register: $address" }
        page = value.toInt()
        // From 0xE0 up, DMA sees work RAM as echo RAM does, even where the CPU sees OAM and I/O.
        val sourcePage = if (page >= ECHO_START_PAGE) page - ECHO_PAGE_OFFSET else page
        for (index in 0 until Oam.ADDRESSES.count()) {
            oam.load(index, readSource((sourcePage shl 8) + index))
        }
        oam.blocked = true
        writingInstruction = true
        remainingTCycles = TRANSFER_T_CYCLES
    }

    /**
     * Advances a running transfer. The transfer starts after the instruction that wrote the
     * register, whose own cycles arrive in the first tick after the write.
     */
    fun tick(tCycles: Int) {
        if (!oam.blocked) return
        if (writingInstruction) {
            writingInstruction = false
            return
        }
        remainingTCycles -= tCycles
        if (remainingTCycles <= 0) oam.blocked = false
    }

    companion object {
        val ADDRESSES: IntRange = 0xFF46..0xFF46

        private const val TRANSFER_T_CYCLES = 640
        private const val ECHO_START_PAGE = 0xE0
        private const val ECHO_PAGE_OFFSET = 0x20
    }
}
