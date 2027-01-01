package com.example.wavefret.practice.neck

import com.example.wavefret.practice.TabNote
import kotlin.random.Random

/**
 * Teaches which note is at each fret. A new place is shown once and then
 * asked both ways, name to fret and fret to name, among those learned
 * before; what was missed comes back more often.
 *
 * @param memory What the player knows so far. Type: Map<TabNote, PlaceMemory>
 * @param random Picks the places; seeded in tests. Type: Random
 */
class NeckCourse(memory: Map<TabNote, PlaceMemory>, private val random: Random = Random.Default) {

    /** What the player knows now, for every place shown so far. Type: Map<TabNote, PlaceMemory> */
    var memory: Map<TabNote, PlaceMemory> = memory
        private set

    /** Step being learned. Type: NeckLevel */
    var level: NeckLevel = firstUnknownLevel()
        private set

    /** Whether the latest answer was the last one a step needed. Type: Boolean */
    var hasJustFinishedLevel = false
        private set

    /** What is being asked. Type: NeckQuestion */
    lateinit var question: NeckQuestion
        private set

    /** Wrong answers to the question. Type: Int */
    var misses = 0
        private set
    private var isAnswerGiven = false
    private var questionsAsked = 0

    /**
     * @param level Step to learn now, even if it is known already. Type: NeckLevel
     * @return Unit
     */
    fun choose(level: NeckLevel) {
        this.level = level
    }

    /**
     * @param level A step. Type: NeckLevel
     * @return How many of its places are known. Type: Int
     */
    fun knownPlaces(level: NeckLevel): Int = level.places.count(::isKnown)

    /**
     * @param canListen Whether the microphone hears the bass; without it nothing can be found, only named. Type: Boolean
     * @return The next question, never about the same pitch as the one before. Type: NeckQuestion
     */
    fun next(canListen: Boolean): NeckQuestion {
        val midiBefore = if (::question.isInitialized) NeckPlaces.midiOf(question.place) else null
        fun isNew(place: TabNote) = NeckPlaces.midiOf(place) != midiBefore
        // Changes every few questions, so the hands aren't called away for each one
        val isFinding = canListen && questionsAsked / QUESTIONS_PER_WAY % 2 == 0
        misses = 0
        isAnswerGiven = false
        hasJustFinishedLevel = false
        question = placeToMeet(::isNew)?.let { NeckQuestion(NeckQuestionKind.MEET, it) } ?: run {
            questionsAsked++
            val kind = if (isFinding) NeckQuestionKind.FIND else NeckQuestionKind.NAME
            NeckQuestion(kind, pick(memory.keys.filter { isNew(it) && (isFinding || it.fret > 0) }))
        }
        return question
    }

    /**
     * @param midiNumber The note the player played or named. Type: Int
     * @return Whether it is the one asked about; for a name, in any octave. Type: Boolean
     */
    fun answer(midiNumber: Int): Boolean {
        val asked = NeckPlaces.midiOf(question.place)
        val isRight = if (question.kind == NeckQuestionKind.NAME) (midiNumber - asked) % SEMITONES_PER_OCTAVE == 0 else midiNumber == asked
        if (isRight) onRight() else {
            misses++
            giveUp()
        }
        return isRight
    }

    /** The player missed it or asked for the answer: it no longer counts, and comes back sooner. */
    fun giveUp() {
        isAnswerGiven = true
        if (question.kind != NeckQuestionKind.MEET) memory += question.place to memory.getValue(question.place).copy(isWeak = true)
    }

    /** Notes a right answer, and goes on to the next step if it was the last one missing. */
    private fun onRight() {
        val wasKnown = isLevelKnown(level)
        val before = memory[question.place] ?: PlaceMemory()
        memory += question.place to when {
            isAnswerGiven || question.kind == NeckQuestionKind.MEET -> before
            question.kind == NeckQuestionKind.FIND -> before.copy(found = before.found + 1, isWeak = false)
            else -> before.copy(named = before.named + 1, isWeak = false)
        }
        if (!wasKnown && isLevelKnown(level)) {
            hasJustFinishedLevel = true
            level = firstUnknownLevel()
        }
    }

    /**
     * @param isNew Whether a place may be asked now. Type: (TabNote) -> Boolean
     * @return The next place to show, or null while enough new ones wait to be remembered. Type: TabNote?
     */
    private fun placeToMeet(isNew: (TabNote) -> Boolean): TabNote? {
        val (shown, unseen) = level.places.partition { it in memory }
        val isBusy = shown.count { it.fret > 0 && memory.getValue(it).rights == 0 } >= NEW_PLACES_AT_ONCE
        return if (isBusy) null else unseen.firstOrNull(isNew)
    }

    /**
     * @param places Places that may be asked. Type: List<TabNote>
     * @return One of them, more likely one that is missed or not known yet. Type: TabNote
     */
    private fun pick(places: List<TabNote>): TabNote {
        var ticket = random.nextInt(places.sumOf(::chancesOf))
        return places.first { place ->
            ticket -= chancesOf(place)
            ticket < 0
        }
    }

    /**
     * @param place A place shown before. Type: TabNote
     * @return How many chances it gets to be asked. Type: Int
     */
    private fun chancesOf(place: TabNote): Int =
        (if (isKnown(place)) 1 else CHANCES_WHILE_LEARNING) + (if (memory.getValue(place).isWeak) CHANCES_AFTER_A_MISS else 0)

    /**
     * @param place A place. Type: TabNote
     * @return Whether the player knows it. Type: Boolean
     */
    private fun isKnown(place: TabNote): Boolean = memory[place]?.isKnownAt(place) == true

    /**
     * @param level A step. Type: NeckLevel
     * @return Whether all of it is known. Type: Boolean
     */
    private fun isLevelKnown(level: NeckLevel): Boolean = level.places.all(::isKnown)

    /** @return The first step with something left to learn, or the last one. Type: NeckLevel */
    private fun firstUnknownLevel(): NeckLevel = NeckLevel.entries.firstOrNull { !isLevelKnown(it) } ?: NeckLevel.entries.last()

    private companion object {
        const val SEMITONES_PER_OCTAVE = 12
        const val QUESTIONS_PER_WAY = 4
        const val NEW_PLACES_AT_ONCE = 2
        const val CHANCES_WHILE_LEARNING = 4
        const val CHANCES_AFTER_A_MISS = 5
    }
}
