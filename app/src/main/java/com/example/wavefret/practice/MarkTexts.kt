package com.example.wavefret.practice

import android.content.res.Resources
import com.example.wavefret.R

/** Names and explains ways to play a note. */
object MarkTexts {

    /** Name and meaning of each one. */
    private val textIds = mapOf(
        NoteMark.DEAD to (R.string.mark_dead to R.string.mark_dead_meaning),
        NoteMark.SLAP to (R.string.mark_slap to R.string.mark_slap_meaning),
        NoteMark.POP to (R.string.mark_pop to R.string.mark_pop_meaning),
        NoteMark.STACCATO to (R.string.mark_staccato to R.string.mark_staccato_meaning),
        NoteMark.ACCENT to (R.string.mark_accent to R.string.mark_accent_meaning),
        NoteMark.PALM_MUTE to (R.string.mark_palm_mute to R.string.mark_palm_mute_meaning),
        NoteMark.LET_RING to (R.string.mark_let_ring to R.string.mark_let_ring_meaning),
        NoteMark.VIBRATO to (R.string.mark_vibrato to R.string.mark_vibrato_meaning),
        NoteMark.HARMONIC to (R.string.mark_harmonic to R.string.mark_harmonic_meaning),
        NoteMark.HALF_BEND to (R.string.mark_half_bend to R.string.mark_half_bend_meaning),
        NoteMark.FULL_BEND to (R.string.mark_full_bend to R.string.mark_full_bend_meaning)
    )

    /**
     * @param resources The app's resources. Type: Resources
     * @param mark A mark. Type: NoteMark
     * @return Its symbol and name. Type: String
     */
    fun nameOf(resources: Resources, mark: NoteMark): String {
        val name = resources.getString(textIds.getValue(mark).first)
        return if (name.equals(mark.symbol, ignoreCase = true)) name else "${mark.symbol}  $name"
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param mark A mark. Type: NoteMark
     * @return What to do for it. Type: String
     */
    fun meaningOf(resources: Resources, mark: NoteMark): String = resources.getString(textIds.getValue(mark).second)
}
