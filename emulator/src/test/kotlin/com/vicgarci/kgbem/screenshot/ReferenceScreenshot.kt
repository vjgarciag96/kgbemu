package com.vicgarci.kgbem.screenshot

import com.vicgarci.kgbem.ppu.Frame
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.assertEquals

/**
 * A reference screenshot as DMG shades 0 (white) to 3 (black), decoded from a PNG in the DMG
 * greys #FFFFFF, #AAAAAA, #555555 and #000000.
 */
class ReferenceScreenshot private constructor(
    private val shades: Array<IntArray>,
) {

    fun shadeAt(x: Int, y: Int): Int = shades[y][x]

    /** Fails with the number of differing pixels and the first of them, unless [frame] is identical. */
    fun assertMatches(frame: Frame) {
        val comparison = compareWith(frame)
        assertEquals(0, comparison.differingPixels, comparison.toString())
    }

    /** Compares every pixel of [frame] with this screenshot, in row-major order. */
    private fun compareWith(frame: Frame): Comparison {
        var differingPixels = 0
        var firstDifference: String? = null
        for (y in 0 until Frame.HEIGHT) {
            for (x in 0 until Frame.WIDTH) {
                val expected = shadeAt(x, y)
                val actual = frame.shadeAt(x, y)
                if (expected == actual) continue
                differingPixels++
                if (firstDifference == null) {
                    firstDifference = "($x, $y): expected shade $expected, got $actual"
                }
            }
        }
        return Comparison(differingPixels, firstDifference)
    }

    private data class Comparison(
        val differingPixels: Int,
        val firstDifference: String?,
    ) {
        override fun toString(): String =
            "$differingPixels pixels differ from the reference screenshot; first at $firstDifference"
    }

    companion object {

        private val SHADES_BY_RGB = mapOf(
            0xFFFFFF to 0,
            0xAAAAAA to 1,
            0x555555 to 2,
            0x000000 to 3,
        )

        /** Reads the PNG at [resourcePath] from the test resources. */
        fun load(resourcePath: String): ReferenceScreenshot {
            val stream = object {}.javaClass.getResourceAsStream(resourcePath)
                ?: error("Missing reference screenshot $resourcePath")
            return decode(stream.use { it.readBytes() }, resourcePath)
        }

        /**
         * Decodes [png], named [name] in error messages. Fails on a size other than the LCD's or
         * a colour other than the four DMG greys, as those mean a wrong fixture.
         */
        fun decode(png: ByteArray, name: String): ReferenceScreenshot {
            val image = ImageIO.read(ByteArrayInputStream(png)) ?: error("Fixture error: $name is not an image")
            check(image.width == Frame.WIDTH && image.height == Frame.HEIGHT) {
                "Fixture error: $name is ${image.width}x${image.height}, not ${Frame.WIDTH}x${Frame.HEIGHT}"
            }
            val shades = Array(Frame.HEIGHT) { y ->
                IntArray(Frame.WIDTH) { x ->
                    val rgb = image.getRGB(x, y) and 0xFFFFFF
                    SHADES_BY_RGB[rgb]
                        ?: error("Fixture error: unexpected colour #%06X at ($x, $y) in $name".format(rgb))
                }
            }
            return ReferenceScreenshot(shades)
        }
    }
}
