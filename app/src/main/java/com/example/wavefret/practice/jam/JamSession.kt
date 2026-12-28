package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.OutputRoute
import kotlin.random.Random

/**
 * One set, start to finish, with no Android in it: it hands out the band's
 * sound piece by piece, takes in what the microphone hears, and can say
 * what is happening at any moment.
 *
 * Every time is in seconds on the jam's timeline, which starts with the
 * first sample of the band. Three threads use it: one plays, one listens
 * and one draws. Drawing only reads finished snapshots, so it never waits.
 *
 * @property startingProfile What is known about the player and phone. Type: JamProfile
 * @property route How the player hears the band. Type: OutputRoute
 * @property sampleRate Samples per second of both speaker and microphone. Type: Int
 * @param random Composes and chooses; seeded in tests. Type: Random
 */
class JamSession(
    private val startingProfile: JamProfile,
    private val route: OutputRoute,
    private val sampleRate: Int,
    random: Random = Random.Default
) {
    /**
     * A turn with its place in time and how its notes turned out so far.
     *
     * @property turn The turn. Type: Turn
     * @property startSeconds When it starts. Type: Double
     * @property notes Each note's outcome; null until decided. Type: List<Boolean?>
     */
    private data class PlacedTurn(val turn: Turn, val startSeconds: Double, val notes: List<Boolean?>)

    private val conductor = JamConductor(RiffComposer(random), random, startingProfile.level, startingProfile.isPlacing)
    private val renderer = BandRenderer(sampleRate, isOnSpeaker = route == OutputRoute.SPEAKER)
    private val listener = BassListener(sampleRate)
    private val delay = DelayEstimator(startingProfile.delaySeconds[route.key] ?: 0.0)
    private val tally = JamTally()
    private val judges = HashMap<Int, RiffJudge>()

    /** Per turn, readings of the microphone with a plucked string in them. */
    private val stringReadings = HashMap<Int, Int>()

    @Volatile private var placed: List<PlacedTurn> = emptyList()
    @Volatile private var run = 0
    private var writtenSamples = 0L
    private var emptyTurns = 0
    private var hasEnded = false
    private var isAbandoned = false

    /**
     * @return The next piece of music, or null when the jam is over. Type: JamAudio?
     */
    fun nextAudio(): JamAudio? {
        val turn = synchronized(this) {
            if (hasEnded) return null
            nextTurn()?.also(::place)
        }
        val parts = turn?.let { BandArranger.arrange(it.riff, it.groove, it.cue) } ?: closing()
        val pulse = (turn ?: placed.last().turn).pulse
        val samples = renderer.render(parts, pulse, turn?.steps ?: Riff.STEPS).let { if (turn == null) it.copyOf(minOf(it.size, (CLOSING_SECONDS * sampleRate).toInt())) else it }
        writtenSamples += samples.size
        return JamAudio(samples, turn)
    }

    /**
     * Plays the set, and composes nothing more once the sound is gone: turns
     * nobody can hear would only count as missed.
     *
     * @param write Plays a piece; false if the sound was closed or broke. Type: suspend (FloatArray) -> Boolean
     * @return True if the set was played to its end. Type: Boolean
     */
    suspend fun playInto(write: suspend (FloatArray) -> Boolean): Boolean {
        while (true) {
            val audio = nextAudio() ?: return true
            if (!write(audio.samples)) return false
        }
    }

    /**
     * @param samples The microphone's next [BassListener.SAMPLES_PER_READING] samples. Type: FloatArray
     * @param endSeconds When the last of them was recorded, on the jam's timeline. Type: Double
     * @return Unit
     */
    @Synchronized
    fun hear(samples: FloatArray, endSeconds: Double) {
        val playedSeconds = endSeconds - delay.seconds
        val turnIndex = placed.indexOfLast { it.startSeconds <= playedSeconds }
        val turn = placed.getOrNull(turnIndex)?.turn
        listener.hear(samples, playedSeconds, isPlayersTurn = turn?.isPlayersTurn != false)
        if (turn?.isPlayersTurn == true && !isHeardIn(turnIndex) && (listener.pitchHz() ?: 0.0) > BELOW_LOW_E_HZ) stringReadings.merge(turnIndex, 1, Int::plus)
        judges.entries.sortedBy { it.key }.forEach { (index, judge) ->
            val results = judge.judge(listener)
            if (results.isNotEmpty()) takeIn(index, results)
        }
    }

    /**
     * @param seconds A moment on the jam's timeline. Type: Double
     * @return What the screen shows then, or null if nothing is playing. Type: JamFrame?
     */
    fun frameAt(seconds: Double): JamFrame? {
        val now = placed.lastOrNull { it.startSeconds <= seconds } ?: return null
        val stepInTurn = now.turn.pulse.stepAt(seconds - now.startSeconds).coerceAtMost(now.turn.steps.toDouble())
        return JamFrame(now.turn, now.turn.firstStep + stepInTurn, now.notes, run)
    }

    /** Notes asked for and not played. Type: Int */
    val missCount: Int @Synchronized get() = tally.notes - tally.hits

    /** The player's place with this set, or what was played of it, counted. Type: JamProfile */
    private val reached: JamProfile get() = startingProfile.after(conductor.level, isFinished = hasEnded && !isAbandoned)

    /** @return How the set went. Type: JamRecap */
    @Synchronized
    fun recap(): JamRecap = JamRecap(
        hitPercent = tally.hitPercent,
        bestRun = tally.bestRun,
        isRecordRun = tally.bestRun > startingProfile.bestRun,
        inThePocket = tally.inThePocket,
        hits = tally.hits,
        nailed = conductor.nailed.toList(),
        levelBefore = startingProfile.bestLevel,
        levelAfter = reached.bestLevel,
        isAbandoned = isAbandoned,
        levelNow = conductor.level,
        minerals = reached.minerals,
        newMineral = (reached.earned - startingProfile.earned).maxOrNull(),
        foundTheLevel = startingProfile.isPlacing && !reached.isPlacing,
        isHeard = stringReadings.keys.any(::isHeardIn)
    )

    /** @return What to remember about the player and phone after this set. Type: JamProfile */
    @Synchronized
    fun profile(): JamProfile = reached.copy(
        bestRun = maxOf(startingProfile.bestRun, tally.bestRun),
        setsPlayed = startingProfile.setsPlayed + if (hasEnded && !isAbandoned) 1 else 0,
        delaySeconds = startingProfile.delaySeconds + (route.key to delay.seconds)
    )

    /**
     * @param turnIndex One of the turns. Type: Int
     * @return Whether a string was heard in it, right or wrong. Type: Boolean
     */
    private fun isHeardIn(turnIndex: Int): Boolean = (stringReadings[turnIndex] ?: 0) >= READINGS_OF_A_STRING

    /** @return The turn that follows, or null when the set is over or nobody can be heard playing. Type: Turn? */
    private fun nextTurn(): Turn? {
        val lastIndex = placed.lastIndex
        val playersScore = judges[lastIndex]?.score?.copy(isHeard = isHeardIn(lastIndex))
        if (playersScore != null) emptyTurns = if (playersScore.hits == 0) emptyTurns + 1 else 0
        isAbandoned = emptyTurns >= EMPTY_TURNS_UNTIL_LEAVING
        val turn = if (isAbandoned) null else conductor.nextTurn(playersScore)
        if (turn == null) hasEnded = true
        // Only between riffs: the player's timing must not jump under their fingers.
        if (turn?.isPlayersTurn != true) delay.settle()
        return turn
    }

    /**
     * @param turn The next turn. Type: Turn
     * @return Unit
     */
    private fun place(turn: Turn) {
        val startSeconds = writtenSamples.toDouble() / sampleRate
        placed = placed + PlacedTurn(turn, startSeconds, List(turn.riff.notes.size) { null })
        judges.values.removeAll { it.isFinished }
        if (!turn.isPlayersTurn) return
        val isLearningDelay = turn.label == TurnLabel.WARM_UP && startingProfile.delaySeconds[route.key] == null
        val reach = if (isLearningDelay) RiffJudge.WARM_UP_REACH_SECONDS else RiffJudge.USUAL_REACH_SECONDS
        judges[placed.lastIndex] = RiffJudge(turn.riff, turn.pulse, startSeconds, reach)
    }

    /**
     * @param index Which turn the notes belong to. Type: Int
     * @param results Notes just decided. Type: List<NoteResult>
     * @return Unit
     */
    private fun takeIn(index: Int, results: List<NoteResult>) {
        results.forEach { result ->
            tally.onNote(result)
            result.offsetSeconds?.let(delay::onHit)
        }
        run = tally.run
        val notes = placed[index].notes.toMutableList()
        results.forEach { notes[it.noteIndex] = it.isHit }
        placed = placed.toMutableList().also { it[index] = it[index].copy(notes = notes) }
    }

    /** @return The last chord, or nothing if there was nobody to end it with. Type: List<BandPart> */
    private fun closing(): List<BandPart> = if (isAbandoned) emptyList() else BandArranger.ending(placed.last().turn.riff)

    private companion object {
        const val CLOSING_SECONDS = 2.5

        /** Turns in a row without one right note: the player left, or the microphone can't hear the bass. */
        const val EMPTY_TURNS_UNTIL_LEAVING = 3

        /** The band's drums are lower than any string: measured at 33 Hz at most, and the low E is at 41. */
        const val BELOW_LOW_E_HZ = 38.0

        /** A tenth of a second: longer than a knock on the phone. */
        const val READINGS_OF_A_STRING = 4
    }
}
