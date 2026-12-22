package com.vicgarci.kgbem.screenshot

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReferenceScreenshotTest {

    @Test
    fun decode_mapsTheFourDmgGreysToShades() {
        val png = png(
            160,
            144,
            mapOf(Pixel(0, 0) to 0xFFFFFF, Pixel(159, 0) to 0xAAAAAA, Pixel(0, 1) to 0x555555, Pixel(5, 143) to 0x000000),
        )

        val screenshot = ReferenceScreenshot.decode(png, "greys.png")

        assertEquals(
            listOf(0, 1, 2, 3),
            listOf(screenshot.shadeAt(0, 0), screenshot.shadeAt(159, 0), screenshot.shadeAt(0, 1), screenshot.shadeAt(5, 143)),
        )
    }

    @Test
    fun decode_withAnotherColour_failsNamingColourAndPosition() {
        val png = png(160, 144, mapOf(Pixel(7, 9) to 0x123456))

        val error = assertFailsWith<IllegalStateException> { ReferenceScreenshot.decode(png, "odd.png") }

        assertEquals("Fixture error: unexpected colour #123456 at (7, 9) in odd.png", error.message)
    }

    @Test
    fun decode_withWrongSize_failsNamingTheSize() {
        val png = png(160, 143, emptyMap())

        val error = assertFailsWith<IllegalStateException> { ReferenceScreenshot.decode(png, "short.png") }

        assertEquals("Fixture error: short.png is 160x143, not 160x144", error.message)
    }

    private data class Pixel(val x: Int, val y: Int)

    /** A white PNG of [width] x [height] with [pixels] set to the given RGB colours. */
    private fun png(width: Int, height: Int, pixels: Map<Pixel, Int>): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until height) for (x in 0 until width) image.setRGB(x, y, 0xFFFFFF)
        pixels.forEach { (pixel, rgb) -> image.setRGB(pixel.x, pixel.y, rgb) }
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }
}
