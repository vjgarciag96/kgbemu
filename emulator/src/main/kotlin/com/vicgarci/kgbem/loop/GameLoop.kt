package com.vicgarci.kgbem.loop

import kotlin.concurrent.thread

/**
 * The main loop: calls [runFrame] at the speed set by [pacer], on a thread of its own, between
 * [start] and [stop]. Those two must be called from one thread.
 *
 * If [runFrame] throws an [IllegalStateException], which is how the CPU reports an opcode that
 * does not exist, the loop ends for good and passes it to [onFailure] on the loop's thread.
 */
class GameLoop(
    private val runFrame: () -> Unit,
    private val onFailure: (IllegalStateException) -> Unit,
    private val pacer: FramePacer = FramePacer(),
) {

    private var loopThread: Thread? = null

    @Volatile
    private var failed = false

    /** Starts or resumes the loop. Does nothing if it is running or has failed. */
    fun start() {
        if (loopThread != null || failed) return
        loopThread = thread(name = "GameLoop") { runUntilInterrupted() }
    }

    /** Pauses the loop. Once this returns, no frame is running and none will until [start]. */
    fun stop() {
        val stopping = loopThread ?: return
        stopping.interrupt()
        stopping.join()
        loopThread = null
    }

    private fun runUntilInterrupted() {
        try {
            pacer.start()
            while (!Thread.currentThread().isInterrupted) {
                runFrame()
                pacer.awaitNextFrame()
            }
        } catch (_: InterruptedException) {
            // Stopped while waiting for the next frame.
        } catch (e: IllegalStateException) {
            failed = true
            onFailure(e)
        }
    }
}
