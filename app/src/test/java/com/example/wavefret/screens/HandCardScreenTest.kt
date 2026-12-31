package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.hands.HandCard
import com.example.wavefret.practice.hands.HandCardActivity
import com.example.wavefret.practice.hands.HandCardStore
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.jam.JamProfile
import com.google.android.material.appbar.MaterialToolbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the app can't hear, how the hands work, is shown one picture at a time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class HandCardScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val store = HandCardStore(application)

    @Before
    fun startOver() {
        store.seen = emptySet()
        QuietMicrophone.allowIn(application)
    }

    private fun Activity.openedCards(): List<Intent> =
        generateSequence { shadowOf(this).nextStartedActivity }.filter { it.component?.className == HandCardActivity::class.java.name }.toList()

    private fun onRiff(check: (ActivityScenario<PracticeActivity>) -> Unit) =
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, "Habanera")).use(check)

    @Test
    fun nothingListensUntilTheCardIsClosed() = onRiff { scenario ->
        scenario.onActivity { activity ->
            assertEquals(1, activity.openedCards().size)
            assertFalse("a string touched while reading starts nothing", activity.isListeningForPluck)
        }
        scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
        scenario.onActivity { activity ->
            assertTrue("never two cards in a row", activity.openedCards().isEmpty())
            assertTrue(activity.isListeningForPluck)
        }
    }

    @Test
    fun turningThePhoneDoesNotBringTheNextCard() = onRiff { scenario ->
        scenario.onActivity { it.openedCards() }
        store.seen = setOf(HandCard.HOLD)
        scenario.recreate()

        scenario.onActivity { assertTrue(it.openedCards().isEmpty()) }
    }

    @Test
    fun aCardOnceOpenedDoesNotComeBack() {
        ActivityScenario.launch<HandCardActivity>(HandCardActivity.intentFor(application, HandCard.PLUCK)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(1, activity.findViewById<ViewGroup>(R.id.handCards).childCount)
                assertTrue("dots alone don't say what they are", activity.findViewById<View>(R.id.handCardCaptionTextView).isVisible)
                activity.findViewById<View>(R.id.handCardDoneButton).performClick()
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(setOf(HandCard.PLUCK), store.seen)
    }

    @Test
    fun theJamAsksItsQuestionFirstAndThenShowsTheCard() {
        ActivityScenario.launch(JamActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.openedCards().isEmpty())
                activity.findViewById<View>(R.id.jamPlacementNewButton).performClick()
                assertEquals(1, activity.openedCards().size)
                assertFalse(activity.isListening)
            }
        }
    }

    @Test
    fun aJamOfAKnownPlayerShowsTheCardBeforeListening() {
        AppContainer(application).jamProfileRepository.save(JamProfile.startingFor(PlayerExperience.NEW))
        ActivityScenario.launch(JamActivity::class.java).use { scenario ->
            scenario.onActivity {
                assertEquals(1, it.openedCards().size)
                assertFalse(it.isListening)
            }
            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { assertTrue(it.isListening) }
        }
    }

    @Test
    fun someoneWhoHasPlayedForYearsIsNotTaughtToHoldABass() {
        ExperiencePreference(application).experience = PlayerExperience.PLAYED_FOR_YEARS
        onRiff { scenario ->
            scenario.onActivity {
                assertTrue(it.openedCards().isEmpty())
                assertFalse("nor which finger to use", it.findViewById<View>(R.id.practiceFingersTextView).isVisible)
            }
        }
    }

    @Test
    fun allCardsCanBeReadAgain() {
        store.seen = HandCard.entries.toSet()
        onRiff { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<MaterialToolbar>(R.id.topAppBar).menu.performIdentifierAction(R.id.practiceHandsMenuItem, 0)
                assertEquals(1, activity.openedCards().size)
            }
        }
        ActivityScenario.launch<HandCardActivity>(HandCardActivity.intentForAll(application)).use { scenario ->
            scenario.onActivity { assertEquals(5, it.findViewById<ViewGroup>(R.id.handCards).childCount) }
        }
    }

    @Test
    fun theDaysWarmUpHasOneReminderForTheHands() {
        store.seen = HandCard.entries.toSet()
        fun reminderIn(title: String, check: (TextView) -> Unit) =
            ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, title)).use { scenario ->
                scenario.onActivity { check(it.findViewById(R.id.practiceHandReminderTextView)) }
            }

        reminderIn("Counting rests") { assertTrue(it.isVisible && it.text.startsWith("For your hands: ")) }
        reminderIn("Open strings") { assertFalse(it.isVisible) }
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-night-xxhdpi", fontScale = 1.5f)
    fun aWarmUpOnASmallPhoneWithLargeText() {
        store.seen = HandCard.entries.toSet()
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, "Counting rests")).use { scenario ->
            scenario.onActivity {
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(it.window.decorView, "hands_warm_up_small")
            }
        }
    }

    private fun showCards(name: String) = HandCard.entries.forEach { card ->
        ActivityScenario.launch<HandCardActivity>(HandCardActivity.intentFor(application, card)).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "hand_${card.name.lowercase()}_$name")
            }
        }
    }

    @Test
    fun cardsInTheDark() = showCards("dark")

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h891dp-notnight-xxhdpi")
    fun cardsInSpanishByDay() = showCards("es")

    @Test
    @Config(qualifiers = "w360dp-h640dp-night-xxhdpi", fontScale = 2f)
    fun cardsWithTheLargestText() = showCards("large")
}
