package com.example.wavefret.common.audio

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pins down that listeners get the microphone one at a time. Modelled in docs/tla/MicrophoneHandover.tla. */
class MicrophoneTurnsTest {

    private val opened = mutableListOf<String>()
    private var openCount = 0
    private var mostOpenAtOnce = 0

    /** A microphone that needs [mayClose] before it is really closed. */
    private fun microphone(name: String, mayClose: CompletableDeferred<Unit>) = flow {
        opened += name
        openCount++
        mostOpenAtOnce = maxOf(mostOpenAtOnce, openCount)
        try {
            emit(name)
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { mayClose.await() }
            openCount--
        }
    }

    private suspend fun letEveryoneRun() = repeat(20) { yield() }

    @Test
    fun aListenerCancelledWhileWaitingDoesNotLetTheNextOneInEarly() = runBlocking {
        val turns = MicrophoneTurns()
        val firstMayClose = CompletableDeferred<Unit>()
        val closesAtOnce = CompletableDeferred(Unit)

        val first = turns.take(microphone("first", firstMayClose)).launchIn(this)
        letEveryoneRun()
        first.cancel()
        val second = turns.take(microphone("second", closesAtOnce)).launchIn(this)
        letEveryoneRun()
        second.cancel()
        val third = turns.take(microphone("third", closesAtOnce)).launchIn(this)
        letEveryoneRun()
        val openedWhileClosing = opened.toList()
        firstMayClose.complete(Unit)
        letEveryoneRun()
        third.cancelAndJoin()

        assertEquals("the first is still closing", listOf("first"), openedWhileClosing)
        assertEquals(listOf("first", "third"), opened)
        assertEquals(1, mostOpenAtOnce)
    }

    @Test
    fun aListenerThatHeardEnoughLeavesTheMicrophoneFree() = runBlocking {
        val turns = MicrophoneTurns()
        val closesAtOnce = CompletableDeferred(Unit)

        assertEquals("first", turns.take(microphone("first", closesAtOnce)).first())
        assertEquals("second", turns.take(microphone("second", closesAtOnce)).first())
        assertEquals(1, mostOpenAtOnce)
    }
}
