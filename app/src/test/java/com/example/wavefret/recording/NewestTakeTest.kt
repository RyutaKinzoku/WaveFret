package com.example.wavefret.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins down which take Stop ends. Modelled in docs/tla/CameraTakes.tla. */
class NewestTakeTest {

    private val newestTake = NewestTake<String>()

    @Test
    fun aTakeThatFinishesLateDoesNotHideTheNewOne() {
        newestTake.begin("first")
        newestTake.begin("second")

        assertFalse(newestTake.end("first"))
        assertEquals("second", newestTake.take)

        assertTrue(newestTake.end("second"))
        assertNull(newestTake.take)
    }
}
