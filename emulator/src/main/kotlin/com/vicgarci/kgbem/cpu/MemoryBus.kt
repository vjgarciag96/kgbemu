package com.vicgarci.kgbem.cpu

import com.vicgarci.kgbem.cartridge.Cartridge

/**
 * The DMG memory map: routes each address to the cartridge, a RAM region, the I/O registers
 * or IE. Until a ROM is loaded, the cartridge areas read 0xFF and ignore writes.
 */
class MemoryBus(
    serialListener: SerialListener? = null,
) : CpuBus {

    private var cartridge: Cartridge? = null
    private val videoRam = Ram(start = 0x8000, size = 0x2000)
    private val workRam = Ram(start = 0xC000, size = 0x2000)
    private val objectAttributeMemory = Ram(start = 0xFE00, size = 0xA0)
    private val ioRegisters = IoRegisters(
        serialListener = serialListener,
        timer = Timer(requestInterrupt = { setInterruptFlagBit(Timer.INTERRUPT_BIT, true) }),
    )
    private val highRam = Ram(start = 0xFF80, size = 0x7F)
    private var interruptEnable: UByte = 0x00.toUByte()

    override fun readByte(address: UShort): UByte {
        return when (val index = address.toInt()) {
            in ROM -> cartridge?.readRom(address) ?: OPEN_BUS
            in VIDEO_RAM -> videoRam.read(index)
            in EXTERNAL_RAM -> cartridge?.readRam(address) ?: OPEN_BUS
            in WORK_RAM -> workRam.read(index)
            in ECHO_RAM -> workRam.read(index - ECHO_OFFSET)
            in OBJECT_ATTRIBUTE_MEMORY -> objectAttributeMemory.read(index)
            in UNUSABLE -> OPEN_BUS
            in IO_REGISTERS -> ioRegisters.read(index)
            in HIGH_RAM -> highRam.read(index)
            else -> interruptEnable
        }
    }

    override fun writeByte(address: UShort, value: UByte) {
        when (val index = address.toInt()) {
            in ROM -> cartridge?.writeRom(address, value)
            in VIDEO_RAM -> videoRam.write(index, value)
            in EXTERNAL_RAM -> cartridge?.writeRam(address, value)
            in WORK_RAM -> workRam.write(index, value)
            in ECHO_RAM -> workRam.write(index - ECHO_OFFSET, value)
            in OBJECT_ATTRIBUTE_MEMORY -> objectAttributeMemory.write(index, value)
            in UNUSABLE -> Unit
            in IO_REGISTERS -> ioRegisters.write(index, value)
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
    }

    private companion object {
        val ROM = 0x0000..0x7FFF
        val VIDEO_RAM = 0x8000..0x9FFF
        val EXTERNAL_RAM = 0xA000..0xBFFF
        val WORK_RAM = 0xC000..0xDFFF
        val ECHO_RAM = 0xE000..0xFDFF
        val OBJECT_ATTRIBUTE_MEMORY = 0xFE00..0xFE9F
        val UNUSABLE = 0xFEA0..0xFEFF
        val IO_REGISTERS = 0xFF00..0xFF7F
        val HIGH_RAM = 0xFF80..0xFFFE
        const val ECHO_OFFSET = 0x2000
        val OPEN_BUS = 0xFF.toUByte()
    }
}
