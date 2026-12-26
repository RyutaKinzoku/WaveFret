package com.example.wavefret.practice.jam

import com.example.wavefret.practice.TabNote
import kotlin.random.Random

/**
 * Composes an endless supply of short riffs the way bassists do: a small
 * idea in the first bar, starting on the home note, and an answer in the
 * second that repeats it with a new ending. Notes mostly repeat or step to
 * a neighbour in the shape, so riffs sound like riffs rather than exercises.
 *
 * @property random Makes every choice; seeded in tests. Type: Random
 */
class RiffComposer(private val random: Random = Random.Default) {

    /**
     * @param level The player's level, from 1. Type: Int
     * @return A riff that usually practises the level's own skill and sometimes one of the two before it. Type: Riff
     */
    fun compose(level: Int): Riff {
        val newSkill = JamSkill.forLevel(level)
        val earlierSkills = JamSkill.entries.subList(maxOf(0, newSkill.ordinal - EARLIER_SKILLS_REVISITED), newSkill.ordinal)
        val isReview = earlierSkills.isNotEmpty() && random.nextDouble() < REVIEW_CHANCE
        return composeFor(if (isReview) earlierSkills.random(random) else newSkill)
    }

    /** @return The riff every set opens with: open E on the beat, easy enough to settle in with. Type: Riff */
    fun warmUp(): Riff {
        val openE = TabNote(0, 0)
        val chord = Chord(RiffNote(0, 1, openE).midiNumber, ChordQuality.MINOR_SEVENTH)
        return Riff("Wake Up", JamSkill.OPEN_STRINGS, listOf(chord, chord), WARM_UP_STEPS.map { RiffNote(it, Riff.STEPS_PER_BEAT, openE) })
    }

    /**
     * Names two notes, a bar each, over the chords a guitarist would call by
     * the same names.
     *
     * @param level The player's level, from 1; it decides which frets they know. Type: Int
     * @return The notes to find. Type: Riff
     */
    fun noteCall(level: Int): Riff {
        val places = CALLED_PLACES.filter { (skill, _) -> skill.level <= level }.flatMap { it.second }
        val first = RiffNote(0, Riff.STEPS_PER_BEAT, places.random(random))
        val second = places.map { first.copy(tabNote = it) }.filter { it.letter != first.letter }.random(random)
        return Riff(
            name = "${first.letter} · ${second.letter}",
            skill = JamSkill.OPEN_STRINGS,
            chords = listOf(first, second).map { Chord(it.midiNumber, ChordQuality.DOMINANT_SEVENTH) },
            notes = CALLED_STEPS.map { step -> (if (step < Riff.STEPS_PER_ROW) first else second).copy(step = step) },
            isNoteCall = true
        )
    }

    /**
     * @param skill What to practise. Type: JamSkill
     * @return A new riff for it. Type: Riff
     */
    fun composeFor(skill: JamSkill): Riff {
        val recipe = RiffRecipe.of(skill)
        val home = recipe.homes.random(random)
        val steps = recipe.rhythms.random(random).let { rhythm -> rhythm.indices.filter { rhythm[it] == 'x' } }
        val isWalking = skill == JamSkill.WALKING
        val question = if (isWalking) walkFrom(home, recipe, steps.size) else questionFor(recipe, home, steps)
        val answer = when {
            isWalking -> walkFrom(home, recipe, steps.size - 1).map(::upAString) + home.copy(fret = home.fret + if (random.nextBoolean()) 1 else -1)
            recipe.movesUpAString -> question.map(::upAString)
            else -> answerTo(question, recipe, home)
        }
        val homeMidi = RiffNote(0, 1, home).midiNumber
        return Riff(
            name = "${ADJECTIVES.random(random)} ${NOUNS.random(random)}",
            skill = skill,
            chords = listOf(Chord(homeMidi, recipe.quality), Chord(if (recipe.movesUpAString) homeMidi + FOURTH_SEMITONES else homeMidi, recipe.quality)),
            notes = timed(
                steps.zip(question) + steps.map { it + Riff.STEPS_PER_ROW }.zip(answer),
                end = if (skill == JamSkill.RUNNING_EIGHTHS) Riff.STEPS else Riff.STEPS - 1
            )
        )
    }

    /**
     * @param recipe Ingredients. Type: RiffRecipe
     * @param home Home note. Type: TabNote
     * @param steps When the bar's notes start. Type: List<Int>
     * @return The first bar's notes, one of them featuring what the skill is about. Type: List<TabNote>
     */
    private fun questionFor(recipe: RiffRecipe, home: TabNote, steps: List<Int>): List<TabNote> {
        val notes = mutableListOf(home)
        while (notes.size < steps.size) notes += nextNote(notes.last(), placesFrom(home, recipe.shape), home)
        val featured = placesFrom(home, recipe.featured)
        if (notes.drop(1).none { it in featured } && notes.size > 1) notes[random.nextInt(1, notes.size)] = featured.random(random)
        return notes
    }

    /**
     * @param question The first bar. Type: List<TabNote>
     * @param recipe Ingredients. Type: RiffRecipe
     * @param home Home note. Type: TabNote
     * @return The same bar with a new ending. Type: List<TabNote>
     */
    private fun answerTo(question: List<TabNote>, recipe: RiffRecipe, home: TabNote): List<TabNote> {
        if (question.size < 2) return question
        val places = placesFrom(home, recipe.shape)
        val kept = question.dropLast(if (question.size > 3) random.nextInt(1, 3) else 1)
        return generateSequence(kept) { it + nextNote(it.last(), places, home) }.first { it.size == question.size }
    }

    /**
     * @param home Home note. Type: TabNote
     * @param recipe Ingredients. Type: RiffRecipe
     * @param noteCount Notes to walk. Type: Int
     * @return Home and then other notes of the chord, none twice, all with a string above them to move up to. Type: List<TabNote>
     */
    private fun walkFrom(home: TabNote, recipe: RiffRecipe, noteCount: Int): List<TabNote> {
        val chordNotes = placesFrom(home, recipe.shape).filter { it != home && it.stringIndex < HIGHEST_STRING }
        return (listOf(home) + chordNotes.shuffled(random)).take(noteCount)
    }

    /**
     * @param previous Note just played. Type: TabNote
     * @param places Places to choose from, lowest first. Type: List<TabNote>
     * @param home Home note. Type: TabNote
     * @return The same note, home, or a neighbour of the previous note. Type: TabNote
     */
    private fun nextNote(previous: TabNote, places: List<TabNote>, home: TabNote): TabNote {
        val choice = random.nextDouble()
        val position = places.indexOf(previous)
        return when {
            choice < REPEAT_CHANCE || position < 0 -> if (position < 0) home else previous
            choice < REPEAT_CHANCE + HOME_CHANCE -> home
            else -> places[(position + listOf(-2, -1, -1, 1, 1, 2).random(random)).coerceIn(places.indices)]
        }
    }

    /**
     * @param home Home note. Type: TabNote
     * @param shape Places relative to it. Type: List<Interval>
     * @return Those on the neck, lowest first. Type: List<TabNote>
     */
    private fun placesFrom(home: TabNote, shape: List<Interval>): List<TabNote> =
        shape.mapNotNull { it.from(home) }.distinct().sortedBy { RiffNote(0, 1, it).midiNumber }

    /**
     * @param note A note. Type: TabNote
     * @return The same fret one string up. Type: TabNote
     */
    private fun upAString(note: TabNote): TabNote = note.copy(stringIndex = note.stringIndex + 1)

    /**
     * @param placed Notes with the steps they start on. Type: List<Pair<Int, TabNote>>
     * @param end Step from which the riff is silent. Type: Int
     * @return Every note with its length: held to the next note, or all kept short. Type: List<RiffNote>
     */
    private fun timed(placed: List<Pair<Int, TabNote>>, end: Int): List<RiffNote> {
        val longest = if (random.nextDouble() < SHORT_NOTES_CHANCE) 1 else LONGEST_NOTE_STEPS
        val heard = placed.filter { (step, _) -> step < end }
        return heard.mapIndexed { index, (step, note) ->
            val nextStep = heard.getOrNull(index + 1)?.first ?: end
            RiffNote(step, minOf(longest, nextStep - step), note)
        }
    }

    private companion object {
        const val EARLIER_SKILLS_REVISITED = 2
        const val REVIEW_CHANCE = 0.35
        const val REPEAT_CHANCE = 0.35
        const val HOME_CHANCE = 0.2
        const val SHORT_NOTES_CHANCE = 0.35
        const val LONGEST_NOTE_STEPS = 3
        const val FOURTH_SEMITONES = 5
        const val HIGHEST_STRING = 3
        val CALLED_STEPS = listOf(0, 4, 8, 12)

        /** The natural notes, as the skills that teach their frets are reached. */
        val CALLED_PLACES = listOf(
            JamSkill.OPEN_STRINGS to listOf(TabNote(0, 0), TabNote(1, 0), TabNote(2, 0), TabNote(3, 0)),
            JamSkill.THIRD_FRET to listOf(TabNote(0, 3), TabNote(1, 3), TabNote(2, 3)),
            JamSkill.SECOND_FRET to listOf(TabNote(1, 2), TabNote(2, 2))
        )
        val WARM_UP_STEPS = listOf(0, 2, 4, 6, 8, 10, 12)

        val ADJECTIVES = listOf(
            "Velvet", "Rusty", "Midnight", "Electric", "Lazy", "Crooked", "Golden", "Restless", "Smoky", "Lucky", "Heavy", "Salty",
            "Sideways", "Hollow", "Neon", "Sleepy", "Wobbly", "Secret", "Burnt", "Silver", "Stubborn", "Humid", "Loose", "Quiet"
        )
        val NOUNS = listOf(
            "Elevator", "Mango", "Taxi", "Lantern", "Staircase", "Raccoon", "Engine", "Puddle", "Balcony", "Comet", "Toaster", "Alley",
            "Harbor", "Pickle", "Satellite", "Jacket", "Kitchen", "Thunder", "Bicycle", "Carpet", "Volcano", "Pigeon", "Basement", "Motel"
        )
    }
}
