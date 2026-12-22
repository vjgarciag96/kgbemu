package com.vicgarci.kgbem.screenshot

import com.vicgarci.kgbem.loadTestRom
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Runs test ROMs that report only through their picture, and checks it against a reference image.
 * The notes beside each ROM say where both come from.
 */
@RunWith(Parameterized::class)
class RomScreenshotTest(
    private val screenshotCase: ScreenshotCase,
) {

    @Test
    fun picture_matchesReferenceScreenshot() {
        val rom = loadTestRom(screenshotCase.romPath)
        val reference = ReferenceScreenshot.load(screenshotCase.referencePath)

        val frame = RomFrameRunner().run(rom)

        reference.assertMatches(frame)
    }

    data class ScreenshotCase(
        val romPath: String,
        val referencePath: String,
    ) {
        override fun toString(): String = romPath
    }

    companion object {

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun roms(): List<ScreenshotCase> = listOf(
            ScreenshotCase("/dmg-acid2/dmg-acid2.gb", "/dmg-acid2/reference-dmg.png"),
            ScreenshotCase("/mooneye/manual-only/sprite_priority.gb", "/mooneye/manual-only/sprite_priority-dmg.png"),
        )
    }
}
