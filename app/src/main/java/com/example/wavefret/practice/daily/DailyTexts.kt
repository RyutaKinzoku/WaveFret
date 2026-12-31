package com.example.wavefret.practice.daily

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.memorize.MemorizeActivity

/** Says what the parts of the day are, and opens them. */
object DailyTexts {

    /**
     * @param resources Resources of a localized context. Type: Resources
     * @param day Today's practice. Type: DailySet
     * @param part One of its parts. Type: DailyPart
     * @return What is played in it, as in "Next: Habanera". Type: String
     */
    fun nameOf(resources: Resources, day: DailySet, part: DailyPart): String =
        day.pieceFor(part)?.let { ShownNames.of(resources, it.title) } ?: resources.getString(R.string.daily_the_jam)

    /**
     * @param context Context to open it from. Type: Context
     * @param day Today's practice. Type: DailySet
     * @param part One of its parts. Type: DailyPart
     * @return What opens it. Type: Intent
     */
    fun intentFor(context: Context, day: DailySet, part: DailyPart): Intent {
        val piece = day.pieceFor(part) ?: return JamActivity.intentAfterPlaying(context)
        return when {
            piece.isMemorized -> MemorizeActivity.intentFor(context, piece.title)
            piece.isRiff -> PracticeActivity.intentToShow(context, piece.title)
            else -> PracticeActivity.intentFor(context, piece.title)
        }
    }

    /**
     * For the reminder and the widget, which open the app from outside. The
     * screen goes on top of whatever is open, such as a song half written,
     * which a new back stack would close.
     *
     * @param context Any context. Type: Context
     * @param day Today's practice. Type: DailySet
     * @param requestCode Tells apart those who ask. Type: Int
     * @return Opens the next part, or the app as it was left once all are done, with the day's look at the strings on top if it is due. Type: PendingIntent
     */
    fun openNext(context: Context, day: DailySet, requestCode: Int): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val next = day.next ?: return PendingIntent.getActivity(
            context, requestCode,
            // The same as touching the app's icon
            Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            flags
        )
        val screen = intentFor(context, day, next).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val isTunerDue = DailyTuningCheck(context).isDue(LocalDay.of(System.currentTimeMillis()))
        val screens = if (isTunerDue) arrayOf(screen, DailyTuningCheck.tunerIntent(context)) else arrayOf(screen)
        return PendingIntent.getActivities(context, requestCode, screens, flags)
    }

    /**
     * @param resources Resources of a localized context. Type: Resources
     * @param step What the run changed. Type: DailyStep
     * @param gig The date being prepared for, if any. Type: Gig?
     * @param today Local day number of now. Type: Long
     * @param knownRiffs Riffs the player can play from memory; said once the day is done. Type: Int
     * @return Text for the end card, or null if the run changed nothing. Type: String?
     */
    fun lineFor(resources: Resources, step: DailyStep, gig: Gig?, today: Long, knownRiffs: Int): String? {
        val proof = if (step.isDayDone && knownRiffs > 0) resources.getQuantityString(R.plurals.home_setlist_ready, knownRiffs, knownRiffs) else null
        return changeFor(resources, step, gig, today)?.let { line -> if (proof == null) line else "$line\n$proof." }
    }

    /**
     * @param resources Resources of a localized context. Type: Resources
     * @param step What the run changed. Type: DailyStep
     * @param gig The date being prepared for, if any. Type: Gig?
     * @param today Local day number of now. Type: Long
     * @return What the run did for the day, or null if nothing. Type: String?
     */
    private fun changeFor(resources: Resources, step: DailyStep, gig: Gig?, today: Long): String? {
        val daysLeft = gig?.daysLeft(today)?.toInt() ?: 0
        return when {
            step.isDayDone && gig != null && daysLeft > 0 -> resources.getQuantityString(R.plurals.daily_done_with_date, daysLeft, daysLeft, gig.name)
            step.isDayDone -> resources.getString(R.string.daily_done)
            step.after.isRehearsal && step.after.next == DailyPart.NEW -> resources.getString(R.string.daily_rehearse)
            DailyPart.NEW in step.finished && step.after.isRehearsal -> resources.getString(R.string.daily_rehearsed)
            DailyPart.NEW in step.finished -> resources.getString(R.string.daily_new_done)
            step.finished.isNotEmpty() -> resources.getString(R.string.daily_counts)
            else -> null
        }
    }
}
