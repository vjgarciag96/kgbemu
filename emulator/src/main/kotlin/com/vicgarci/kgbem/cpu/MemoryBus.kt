package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.cartridge.Cartridge
import com.vicgarci.kgbem.ppu.FrameListener
import com.vicgarci.kgbem.ppu.Ppu

/**
 * The DMG memory map: routes each address to the cartridge, the PPU's VRAM, a RAM region, the
 * I/O registers or IE. Until a ROM is loaded, the cartridge areas read 0xFF and ignore writes.
 *
 * The PPU starts as the boot ROM leaves it, with the LCD on, and hands each frame it completes
 * to [frameListener].
 */
class MemoryBus(
    serialListener: SerialListener? = null,
    frameListener: FrameListener? = null,
) : CpuBus {

    private var cartridge: Cartridge? = null
    private val ppu = Ppu.postBoot(
        requestVBlankInterrupt = { requestInterrupt(Interrupt.VBLANK) },
        requestStatInterrupt = { requestInterrupt(Interrupt.STAT) },
        frameListener = frameListener,
    )
    private val workRam = Ram(WORK_RAM)
    private val objectAttributeMemory = Ram(OBJECT_ATTRIBUTE_MEMORY)
    private val ioRegisters = IoRegisters(
        serialListener = serialListener,
        timer = Timer(requestInterrupt = { requestInterrupt(Interrupt.TIMER) }),
        ppu = ppu,
    )
    private val highRam = Ram(HIGH_RAM)
    private var interruptEnable: UByte = 0x00.toUByte()

    override fun readByte(address: UShort): UByte {
        return when (val index = address.toInt()) {
            in ROM -> cartridge?.readRom(address) ?: OPEN_BUS
            in Ppu.VRAM_ADDRESSES -> ppu.readVram(index)
            in EXTERNAL_RAM -> cartridge?.readRam(address) ?: OPEN_BUS
            in WORK_RAM -> workRam.read(index)
            in ECHO_RAM -> workRam.read(index - ECHO_OFFSET)
            in OBJECT_ATTRIBUTE_MEMORY -> objectAttributeMemory.read(index)
            in UNUSABLE -> OPEN_BUS
            in IoRegisters.ADDRESSES -> ioRegisters.read(index)
            in HIGH_RAM -> highRam.read(index)
            else -> interruptEnable
        }
    }

    override fun writeByte(address: UShort, value: UByte) {
        when (val index = address.toInt()) {
            in ROM -> cartridge?.writeRom(address, value)
            in Ppu.VRAM_ADDRESSES -> ppu.writeVram(index, value)
            in EXTERNAL_RAM -> cartridge?.writeRam(address, value)
            in WORK_RAM -> workRam.write(index, value)
            in ECHO_RAM -> workRam.write(index - ECHO_OFFSET, value)
            in OBJECT_ATTRIBUTE_MEMORY -> objectAttributeMemory.write(index, value)
            in UNUSABLE -> Unit
            in IoRegisters.ADDRESSES -> ioRegisters.write(index, value)
            in HIGH_RAM -> highRam.write(index, value)
            else -> interruptEnable = value
        }
    }

    /**
     * Inserts the cartridge described by [rom]'s header, replacing any previous one.
     *
     * @throws IllegalArgumentException for unsupported or inconsistent headers.
     */
    fun loadRom(rom: ByteArray) {
        cartridge = Cartridge.fromRom(rom)
    }

    override fun tick(tCycles: Int) {
        ioRegisters.tick(tCycles)
        ppu.tick(tCycles)
    }

    private companion object {
        val ROM = 0x0000..0x7FFF
        val EXTERNAL_RAM = 0xA000..0xBFFF
        val WORK_RAM = 0xC000..0xDFFF
        val ECHO_RAM = 0xE000..0xFDFF
        val OBJECT_ATTRIBUTE_MEMORY = 0xFE00..0xFE9F
        val UNUSABLE = 0xFEA0..0xFEFF
        val HIGH_RAM = 0xFF80..0xFFFE
        const val ECHO_OFFSET = 0x2000
        val OPEN_BUS = 0xFF.toUByte()
    }
}
