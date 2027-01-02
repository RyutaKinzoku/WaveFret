package com.example.wavefret.practice.showpiece

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyRiffsTest {

    private val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().associateBy { it.title }

    private fun lessonOf(title: String): Exercise = lessons.getValue(title)

    /** Note names without octaves, as a musician would say the tune. */
    private fun namesOf(title: String): String {
        val names = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val openStrings = listOf(28, 33, 38, 43)
        return lessonOf(title).notes.joinToString(" ") { names[(openStrings[it.stringIndex] + it.fret) % 12] }
    }

    @Test
    fun theTunesHaveTheRightNotes() {
        assertEquals("C G G A G B C", namesOf("Shave and a Haircut"))
        assertEquals("G G G D# F F F D", namesOf("Beethoven's Fifth"))
        assertEquals("B B B B B B B D G A B", namesOf("Jingle Bells"))
        assertEquals("G G A G C B G G A G D C G G G E C B A F F E C D C", namesOf("Happy Birthday"))
        // As printed in the traditional score, G major
        assertEquals(
            "D D G G F# G A F# G A B G A B C C C B A G F# A G F# G A B C A G B A F# F# G A B G B A F# F# G A B G G C C C C B G F# G A B C A G",
            namesOf("Las Mañanitas")
        )
        assertEquals("B B C D D C B A G G A B B A A B B C D D C B A G G A B A G G", namesOf("Ode to Joy"))
        assertEquals("D A F A D A F A D A F A D A F A", namesOf("Habanera"))
        assertEquals("E F# G A B G B A# F# A# A F A E F# G A B G B E D B G B D", namesOf("In the Hall of the Mountain King"))
        assertEquals("E B C D C B A A C E D C B C D E C A A", namesOf("Korobeiniki"))
        assertEquals("G A C B A D D D E B C A A A C B A G G F# E D C B A G", namesOf("Can-can"))
    }

    @Test
    fun everyBuiltInRiffHasARealRhythmInWholeBars() = PartyRiffs.all.forEach { riff ->
        val lesson = lessonOf(riff.title)

        assertEquals(riff.title, false, lesson.rhythm?.isGuess)
        assertEquals("${riff.title} ends on a bar line", 0.0, LessonTimeline(lesson).totalBeats % 4, 1e-9)
    }

    @Test
    fun bothBirthdaySongsHaveABassPartAsLongAsTheTune() {
        fun beats(title: String) = LessonTimeline(lessonOf(title)).totalBeats

        assertEquals(beats("Happy Birthday"), beats("Happy Birthday (bass part)"), 1e-9)
        assertEquals(beats("Las Mañanitas"), beats("Las Mañanitas (bass part)"), 1e-9)
    }

    @Test
    fun theyStayInTheFirstFrets() = PartyRiffs.all.forEach { riff ->
        assertTrue(riff.title, lessonOf(riff.title).notes.all { it.fret <= 5 })
    }

    @Test
    fun theFirstOneIsShortEnoughForAFirstMinute() {
        val first = PartyRiffs.all.first()

        assertTrue(lessonOf(first.title).noteCount <= 8)
    }

    /** Only tunes whose notes belong to everyone come with the app; the player looks up any other song by its name. */
    @Test
    fun everyRiffIsAPublicDomainTuneThatComesWithTheApp() {
        val authors = setOf(
            "Traditional", "Russian folk song", "Ludwig van Beethoven", "James Lord Pierpont", "Patty and Mildred Hill",
            "Georges Bizet", "Edvard Grieg", "Jacques Offenbach"
        )

        assertEquals(emptyList<String>(), PartyRiffs.all.map { it.title }.filterNot(lessons::containsKey))
        assertEquals(emptyList<String>(), PartyRiffs.all.map { it.artist }.filterNot(authors::contains))
        assertEquals(PartyRiffs.all.size, PartyRiffs.all.map { it.title }.distinct().size)
    }

    @Test
    fun aSongIsListedOnceWithItsBassPartRightAfterIt() {
        val titles = lessons.keys.toList()

        assertEquals(listOf("Las Mañanitas", "Las Mañanitas (bass part)"), titles.filter { "Mañanitas" in it })
        for (song in listOf("Happy Birthday", "Las Mañanitas")) assertEquals("$song (bass part)", titles[titles.indexOf(song) + 1])
    }
}
