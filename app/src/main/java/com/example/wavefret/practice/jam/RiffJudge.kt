package com.example.wavefret.practice.jam

/**
 * How one note of a riff turned out.
 *
 * @property noteIndex Which note. Type: Int
 * @property offsetSeconds How long after its moment it was plucked (negative for early), or null if it was missed. Type: Double?
 */
data class NoteResult(val noteIndex: Int, val offsetSeconds: Double?) {
    /** True if the note was played. Type: Boolean */
    val isHit: Boolean get() = offsetSeconds != null
}

/**
 * How a turn is going.
 *
 * @property hits Notes played so far. Type: Int
 * @property notes Notes judged so far. Type: Int
 * @property isHeard False if no string was heard at all: the microphone's failure, or nobody playing. Type: Boolean
 */
data class TurnScore(val hits: Int, val notes: Int, val isHeard: Boolean = true) {
    /** Share of the judged notes that were played, 0..1. Type: Double */
    val share: Double get() = if (notes == 0) 0.0 else hits.toDouble() / notes
}

/**
 * Follows one turn at a riff and decides, note by note, whether it was
 * played. It would rather credit a doubtful pluck than deny a real one:
 * being told you missed a note you played is what makes people put the bass
 * down. The one thing it insists on is a new pluck when a note repeats.
 *
 * @property riff The riff being played. Type: Riff
 * @property pulse Its tempo and swing. Type: Pulse
 * @property startSeconds When the turn starts, on the jam's timeline. Type: Double
 * @property reachSeconds How far from its moment a note may be played. Type: Double
 */
class RiffJudge(
    private val riff: Riff,
    pulse: Pulse,
    startSeconds: Double,
    private val reachSeconds: Double = USUAL_REACH_SECONDS
) {
    private val dueSeconds = riff.notes.map { startSeconds + pulse.secondsAtStep(it.step) }
    private val results = arrayOfNulls<NoteResult>(riff.notes.size)

    /** True once every note has been judged. Type: Boolean */
    val isFinished: Boolean get() = results.none { it == null }

    /** How the turn is going. Type: TurnScore */
    val score: TurnScore get() = TurnScore(hits = results.count { it?.isHit == true }, notes = results.count { it != null })

    /**
     * @param hearing What can be heard now. Type: Hearing
     * @return Notes decided by it, in order. Type: List<NoteResult>
     */
    fun judge(hearing: Hearing): List<NoteResult> = riff.notes.indices
        .filter { results[it] == null }
        .mapNotNull { index -> resultFor(index, hearing)?.also { results[index] = it } }

    /**
     * @param index A note not judged yet. Type: Int
     * @param hearing What can be heard now. Type: Hearing
     * @return Its result, or null while it is still open. Type: NoteResult?
     */
    private fun resultFor(index: Int, hearing: Hearing): NoteResult? {
        val due = dueSeconds[index]
        val reach = reachOf(index)
        val now = hearing.nowSeconds
        if (now < due - reach + SHORTEST_LISTEN_SECONDS) return null
        if (now > due + reach + LONGEST_WAIT_SECONDS) return NoteResult(index, offsetSeconds = null)
        if (!isPlayed(index, hearing)) return null

        val pluck = hearing.pluckBetween(due - reach, minOf(now - PLUCK_BUILD_SECONDS, due + reach)) ?: return null
        val isClear = pluck.rise >= CLEAR_RISE
        val isLastChance = now >= due + reach + LAST_CHANCE_SECONDS
        val isRepeat = index > 0 && riff.notes[index - 1].midiNumber == riff.notes[index].midiNumber
        val counts = isClear || (isLastChance && (!isRepeat || pluck.rise >= FAINT_RISE))
        return if (counts) NoteResult(index, pluck.seconds - due) else null
    }

    /**
     * @param index The note asked for. Type: Int
     * @param hearing What can be heard now. Type: Hearing
     * @return Whether it sounds; for a called note, in any octave on the neck. Type: Boolean
     */
    private fun isPlayed(index: Int, hearing: Hearing): Boolean {
        val midiNumber = riff.notes[index].midiNumber
        if (!riff.isNoteCall) {
            val noteBefore = riff.notes.getOrNull(index - 1)?.takeIf { it.tabNote.stringIndex != riff.notes[index].tabNote.stringIndex }
            return hearing.isSounding(midiNumber, noteBefore?.midiNumber)
        }
        // A high note sounds a little like the one an octave and a fifth below it
        return NECK.any { (it - midiNumber) % SEMITONES_IN_OCTAVE == 0 && hearing.isSounding(it) && !hearing.isSounding(it + OCTAVE_AND_FIFTH) }
    }

    /**
     * @param index A note. Type: Int
     * @return How far from its moment it may be played without running into its neighbours, in seconds. Type: Double
     */
    private fun reachOf(index: Int): Double {
        val sincePrevious = dueSeconds.getOrNull(index - 1)?.let { dueSeconds[index] - it } ?: Double.MAX_VALUE
        val untilNext = dueSeconds.getOrNull(index + 1)?.let { it - dueSeconds[index] } ?: Double.MAX_VALUE
        return minOf(reachSeconds, sincePrevious / 2, untilNext / 2)
    }

    companion object {
        /** Reach once the phone's delay is known. Type: Double */
        const val USUAL_REACH_SECONDS = 0.18

        /** Reach while the phone's delay is still being learned. Type: Double */
        const val WARM_UP_REACH_SECONDS = 0.35

        /** From the open E to the 12th fret of the G string, as MIDI note numbers. */
        private val NECK = 28..55
        private const val SEMITONES_IN_OCTAVE = 12
        private const val OCTAVE_AND_FIFTH = 19

        private const val SHORTEST_LISTEN_SECONDS = 0.06
        private const val PLUCK_BUILD_SECONDS = 0.03
        private const val LAST_CHANCE_SECONDS = 0.06
        private const val LONGEST_WAIT_SECONDS = 0.14
        private const val CLEAR_RISE = 1.5
        private const val FAINT_RISE = 1.12
    }
}
