package com.vicgarci.kgbem.loop

import org.junit.After
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GameLoopTest {

    private val frames = AtomicInteger()
    private val failure = AtomicReference<IllegalStateException>()

    @Volatile
    private var frameRan = CountDownLatch(1)

    @Volatile
    private var frameThread: Thread? = null
    private val loop = GameLoop(
        runFrame = {
            frameThread = Thread.currentThread()
            frames.incrementAndGet()
            frameRan.countDown()
        },
        onFailure = failure::set,
    )

    @After
    fun stopLoop() = loop.stop()

    @Test
    fun start_runsFramesOnAnotherThread() {
        loop.start()

        awaitFrames(3)
        assertNotEquals(Thread.currentThread(), frameThread)
    }

    @Test
    fun stop_endsTheThread_andStartResumes() {
        loop.start()
        awaitFrames(1)

        loop.stop()
        assertEquals(false, frameThread?.isAlive)

        loop.start()
        awaitFrames(1)
    }

    @Test(timeout = 10_000)
    fun stop_whileWaitingForTheNextFrame_doesNotWaitForIt() {
        val waiting = CountDownLatch(1)
        val pacer = FramePacer(sleepNanos = {
            waiting.countDown()
            Thread.sleep(60_000)
        })
        val waitingLoop = GameLoop(runFrame = {}, onFailure = failure::set, pacer = pacer)
        waitingLoop.start()
        waiting.await()

        waitingLoop.stop()
    }

    @Test
    fun runFrame_failing_reportsItOnceAndDoesNotRunAgain() {
        val calls = AtomicInteger()
        val reported = CountDownLatch(1)
        val failingLoop = GameLoop(
            runFrame = {
                calls.incrementAndGet()
                error("Invalid instruction")
            },
            onFailure = {
                failure.set(it)
                reported.countDown()
            },
        )

        failingLoop.start()
        assertTrue(reported.await(5, SECONDS))
        failingLoop.stop()
        failingLoop.start()
        failingLoop.stop()

        assertEquals("Invalid instruction", failure.get().message)
        assertEquals(1, calls.get())
    }

    private fun awaitFrames(count: Int) {
        frameRan = CountDownLatch(count)
        assertTrue(frameRan.await(5, SECONDS), "the loop ran ${frames.get()} frames")
    }
}
