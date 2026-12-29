package com.example.wavefret.practice

import android.content.res.Resources
import com.example.wavefret.R
import kotlin.math.abs

/** Names key signatures for the buttons that choose them. */
object KeyTexts {

    /** Every key as its sharps, or flats when negative, simplest first. Type: List<Int> */
    val IN_ORDER: List<Int> = listOf(0) + (1..7) + (1..7).map { -it }

    /**
     * @param resources The app's resources. Type: Resources
     * @param fifths Sharps of a key signature, or flats when negative. Type: Int
     * @return It as a chip says it, such as "2 ♭". Type: String
     */
    fun nameOf(resources: Resources, fifths: Int): String {
        val sign = KeySignature(fifths).accidental ?: return resources.getString(R.string.write_key_none)
        return resources.getString(R.string.write_key_signs, abs(fifths), sign.symbol)
    }
}
