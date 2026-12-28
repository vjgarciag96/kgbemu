package com.vicgarci.kgbem.loop

import com.vicgarci.kgbem.loop.FramePacer.Companion.NANOS_PER_FRAME
import org.junit.Test
import kotlin.test.assertEquals

class FramePacerTest {

    private var now = 5_000L
    private val sleeps = mutableListOf<Long>()
    private var oversleep = 0L
    private val pacer = FramePacer(
        nanoTime = { now },
        sleepNanos = { nanos ->
            sleeps += nanos
            now += nanos + oversleep
        },
    ).apply { start() }

    @Test
    fun period_isDmgSpeed() {
        assertEquals(59.7275, 1e9 / NANOS_PER_FRAME, absoluteTolerance = 0.0001)
    }

    @Test
    fun awaitNextFrame_sleepsForWhatTheFrameLeft() {
        runFrame(taking = 2_000_000)

        assertEquals(listOf(NANOS_PER_FRAME - 2_000_000), sleeps)
    }

    @Test
    fun awaitNextFrame_afterOversleeping_shortensTheNextSleep() {
        oversleep = 300_000
        runFrame(taking = 0)
        runFrame(taking = 0)

        assertEquals(listOf(NANOS_PER_FRAME, NANOS_PER_FRAME - 300_000), sleeps)
    }

    @Test
    fun awaitNextFrame_afterASlowFrame_catchesUp() {
        runFrame(taking = 2 * NANOS_PER_FRAME)
        runFrame(taking = 0)
        runFrame(taking = 0)

        assertEquals(listOf(NANOS_PER_FRAME), sleeps, "the second frame follows at once, the third is on time")
    }

    @Test
    fun awaitNextFrame_afterALongStall_continuesAtNormalSpeed() {
        runFrame(taking = 100 * NANOS_PER_FRAME)
        runFrame(taking = 0)

        assertEquals(listOf(NANOS_PER_FRAME), sleeps)
    }

    @Test
    fun start_afterAPause_timesFromThere() {
        runFrame(taking = 0)
        now += 2 * NANOS_PER_FRAME
        pacer.start()
        runFrame(taking = 0)

        assertEquals(listOf(NANOS_PER_FRAME, NANOS_PER_FRAME), sleeps)
    }

    private fun runFrame(taking: Long) {
        now += taking
        pacer.awaitNextFrame()
    }
}
