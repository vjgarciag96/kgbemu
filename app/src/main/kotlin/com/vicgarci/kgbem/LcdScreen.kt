package com.vicgarci.kgbem

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vicgarci.kgbem.ppu.Frame

/**
 * Draws the frame [frame] returns, centred and as large as fits at a whole number of screen pixels
 * per LCD pixel, so that all of them are sharp and the same size.
 *
 * [frame] is read only while drawing, so a new frame redraws without recomposing.
 */
@Composable
fun LcdScreen(frame: () -> Frame?, modifier: Modifier = Modifier) {
    val picture = remember { LcdPicture() }
    Canvas(modifier) {
        val current = frame() ?: return@Canvas
        val scale = minOf(size.width.toInt() / Frame.WIDTH, size.height.toInt() / Frame.HEIGHT).coerceAtLeast(1)
        val scaledSize = IntSize(Frame.WIDTH * scale, Frame.HEIGHT * scale)
        drawImage(
            image = picture.show(current),
            dstOffset = IntOffset(
                (size.width.toInt() - scaledSize.width) / 2,
                (size.height.toInt() - scaledSize.height) / 2,
            ),
            dstSize = scaledSize,
            filterQuality = FilterQuality.None,
        )
    }
}

/** A bitmap of the LCD's size, reused for every frame. */
private class LcdPicture {

    private val bitmap = Bitmap.createBitmap(Frame.WIDTH, Frame.HEIGHT, Bitmap.Config.ARGB_8888)
    private val image = bitmap.asImageBitmap()
    private val pixels = IntArray(Frame.WIDTH * Frame.HEIGHT)

    fun show(frame: Frame) = image.also {
        for (y in 0 until Frame.HEIGHT) {
            for (x in 0 until Frame.WIDTH) {
                pixels[y * Frame.WIDTH + x] = SHADE_COLORS[frame.shadeAt(x, y)]
            }
        }
        bitmap.setPixels(pixels, 0, Frame.WIDTH, 0, 0, Frame.WIDTH, Frame.HEIGHT)
    }

    private companion object {
        /** ARGB greys for the DMG shades, from 0 (white) to 3 (black). */
        val SHADE_COLORS = longArrayOf(0xFFFFFFFF, 0xFFAAAAAA, 0xFF555555, 0xFF000000)
            .map { it.toInt() }
            .toIntArray()
    }
}
