package com.vicgarci.kgbem.mooneye

import com.vicgarci.kgbem.loadTestRom
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.test.assertTrue

/**
 * Runs each of Mooneye's MBC1, MBC5 and acceptance test ROMs and checks it finishes with the
 * pass registers.
 *
 * @param romPath path of the ROM under the `/mooneye/` resources, without the `.gb` extension.
 */
@RunWith(Parameterized::class)
class MooneyeRomTest(
    private val romPath: String,
) {

    @Test
    fun romPasses() {
        val rom = loadTestRom("/mooneye/$romPath.gb")

        val result = MooneyeRomRunner().run(rom)

        assertTrue(
            result.passed,
            "$romPath did not pass: registers B,C,D,E,H,L = " +
                "${result.registers?.map { "0x%02X".format(it.toInt()) } ?: "LD B,B not executed"} " +
                "(expected 3,5,8,13,21,34; 0x42 in every register means the ROM reported a " +
                "failure), step limit hit: ${result.stepLimitHit}, steps: ${result.steps}, " +
                "CPU error: ${result.cpuError}",
        )
    }

    companion object {

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun roms(): List<String> = listOf(
            "emulator-only/mbc1/bits_bank1",
            "emulator-only/mbc1/bits_bank2",
            "emulator-only/mbc1/bits_mode",
            "emulator-only/mbc1/bits_ramg",
            "emulator-only/mbc1/ram_64kb",
            "emulator-only/mbc1/ram_256kb",
            "emulator-only/mbc1/rom_512kb",
            "emulator-only/mbc1/rom_1Mb",
            "emulator-only/mbc1/rom_2Mb",
            "emulator-only/mbc1/rom_4Mb",
            "emulator-only/mbc1/rom_8Mb",
            "emulator-only/mbc1/rom_16Mb",
            "emulator-only/mbc5/rom_512kb",
            "emulator-only/mbc5/rom_1Mb",
            "emulator-only/mbc5/rom_2Mb",
            "emulator-only/mbc5/rom_4Mb",
            "emulator-only/mbc5/rom_8Mb",
            "emulator-only/mbc5/rom_16Mb",
            "emulator-only/mbc5/rom_32Mb",
            "emulator-only/mbc5/rom_64Mb",
            "acceptance/bits/mem_oam",
            "acceptance/oam_dma/basic",
            "acceptance/oam_dma/reg_read",
            "acceptance/oam_dma/sources-GS",
            "acceptance/oam_dma_timing",
            "acceptance/oam_dma_restart",
            "acceptance/ppu/stat_irq_blocking",
            "acceptance/ppu/vblank_stat_intr-GS",
            "acceptance/ppu/intr_1_2_timing-GS",
            "acceptance/ppu/intr_2_0_timing",
        )
    }
}
