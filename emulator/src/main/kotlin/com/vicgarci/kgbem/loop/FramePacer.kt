package com.vicgarci.kgbem.loop

/**
 * Spaces frames out to DMG speed, about 59.7 per second.
 *
 * Each frame is due one period after the previous one was due, not after it finished, so
 * inaccurate sleeps and slow frames do not add up. A loop that falls more than
 * [MAX_FRAMES_BEHIND] frames behind continues from the current time instead of rushing to catch up.
 *
 * [nanoTime] is a monotonic clock, and [sleepNanos] blocks for about the given time.
 */
class FramePacer(
    private val nanoTime: () -> Long = System::nanoTime,
    private val sleepNanos: (Long) -> Unit = ::sleep,
) {

    private var nextFrameAt = 0L

    /** Starts timing from now. Call before the first frame, and again after a pause. */
    fun start() {
        nextFrameAt = nanoTime()
    }

    /** Call after each frame: blocks until the next one is due. */
    fun awaitNextFrame() {
        nextFrameAt += NANOS_PER_FRAME
        val now = nanoTime()
        val untilNextFrame = nextFrameAt - now
        when {
            untilNextFrame > 0 -> sleepNanos(untilNextFrame)
            untilNextFrame < -MAX_FRAMES_BEHIND * NANOS_PER_FRAME -> nextFrameAt = now
        }
    }

    companion object {
        const val NANOS_PER_FRAME =
            GameBoy.T_CYCLES_PER_FRAME * 1_000_000_000L / GameBoy.T_CYCLES_PER_SECOND
        const val MAX_FRAMES_BEHIND = 3

        private const val NANOS_PER_MILLI = 1_000_000L

        private fun sleep(nanos: Long) {
            Thread.sleep(nanos / NANOS_PER_MILLI, (nanos % NANOS_PER_MILLI).toInt())
        }
    }
}
