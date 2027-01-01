package com.example.wavefret.practice.neck

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.backup.ProgressContents
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What is known of the neck stays on the phone and moves with the player's progress. */
@RunWith(RobolectricTestRunner::class)
class NeckStoreTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val places = mapOf(TabNote(0, 3) to PlaceMemory(found = 2, named = 1), TabNote(2, 10) to PlaceMemory(isWeak = true))

    @Test
    fun everyPlaceIsRemembered() {
        NeckStore(application).save(places)
        assertEquals(places, NeckStore(application).load())
    }

    @Test
    fun whatCannotBeReadIsLeftOut() {
        NeckStore(application).save(places)
        application.getSharedPreferences(NeckStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit()
            .putString("place_0_1", "nonsense").putString("place_9", "1,1,false").putString("place_7_1", "1,1,false").putInt("place_1_2", 3).commit()
        assertEquals(places, NeckStore(application).load())
    }

    @Test
    fun theDailyRoundComesOnceADayUntilItIsSwitchedOff() {
        val round = DailyNeckRound(application)
        assertTrue(round.isDue(100))
        round.markDone(100)
        assertFalse(round.isDue(100))
        assertTrue(round.isDue(101))
        round.isOn = false
        assertFalse(round.isDue(101))
    }

    @Test
    fun itMovesWithTheProgress() = assertTrue(NeckStore.PREFERENCES_NAME in ProgressContents.PREFERENCES)
}
