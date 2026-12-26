package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.showpiece.PartyRiffs
import com.example.wavefret.practice.songsearch.SongsToLearn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrooveTabsTest {

    private val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().associateBy { it.title }

    /** Title, beats in a bar, and the note each bar starts on. */
    private val grooves = listOf(
        Triple("Four-chord circle", 4, "A F# D E A"),
        Triple("One-string climb", 4, "E B E A E"),
        Triple("Short notes and silence", 4, "A A D E A"),
        Triple("Disco octaves", 4, "A G F G A"),
        Triple("Long notes", 4, "D A# G A# D"),
        Triple("Steady eighths", 4, "A G F G A"),
        Triple("Twelve-bar blues", 4, "A A A A D D A A E D A A"),
        Triple("Slow minor groove", 4, "A F D E A"),
        Triple("String skipping", 4, "E B C G E"),
        Triple("Short fast notes", 4, "C G# F G C"),
        Triple("Show-tune two-beat", 4, "C A D G C"),
        Triple("Minor swing walk", 4, "D A# A D A# D"),
        Triple("Walking through fourths", 4, "A D G C F B E A"),
        Triple("Broken chords in three", 3, "C A D G C"),
        Triple("Fast minor waltz", 3, "E C D C E"),
        Triple("Roots with fills", 4, "D A B G D"),
        Triple("Loud rock roots", 4, "E A G C E"),
        Triple("Tight and muted", 4, "E D C D E"),
        Triple("Latin one-four-five", 4, "C F G F C"),
        Triple("Celebration waltz", 3, "A D E A A D E A"),
        Triple("Minor show waltz", 3, "C A B E C A B E"),
        Triple("Theatre swing", 4, "D F# B A D D"),
        Triple("Bright pop roots", 4, "C F C E C D F C C"),
        Triple("Bouncy major roots", 4, "F C A# D F"),
        Triple("Major turns minor", 4, "A B D D A"),
        Triple("Spy minor", 4, "G G C D G"),
        Triple("Punk roots", 4, "E B C# G# E"),
        Triple("Fast disco in E minor", 4, "E C B A E")
    )

    /** The note each bar begins with, which must be played on its first beat. */
    private fun barRoots(lesson: Exercise, beatsPerBar: Int): String {
        val names = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val openStrings = listOf(28, 33, 38, 43)
        val timeline = LessonTimeline(lesson)
        return lesson.notes.indices.filter { timeline.noteStartBeat(it) % beatsPerBar == 0.0 }
            .joinToString(" ") { names[(openStrings[lesson.notes[it].stringIndex] + lesson.notes[it].fret) % 12] }
    }

    @Test
    fun everyGrooveFollowsItsChordsInWholeBars() = grooves.forEach { (title, beatsPerBar, roots) ->
        val lesson = lessons.getValue(title)

        assertEquals(title, roots, barRoots(lesson, beatsPerBar))
        assertEquals("$title ends on a bar line", 0.0, LessonTimeline(lesson).totalBeats % beatsPerBar, 1e-9)
        assertTrue("$title stays low on the neck", lesson.notes.all { it.fret <= 7 })
    }

    /** The other notes make the chord: the major third in the V of a minor key, and three different notes where there is room. */
    @Test
    fun theChordNotesAreRight() {
        fun notesOf(title: String, bar: Int): Set<Int> {
            val lesson = lessons.getValue(title)
            val timeline = LessonTimeline(lesson)
            return lesson.notes.indices.filter { (timeline.noteStartBeat(it) / 4).toInt() == bar }.map { (listOf(28, 33, 38, 43)[lesson.notes[it].stringIndex] + lesson.notes[it].fret) % 12 }.toSet()
        }

        assertEquals("E and G sharp", setOf(4, 8), notesOf("Slow minor groove", bar = 3))
        assertEquals("C, E flat and G", setOf(0, 3, 7), notesOf("Spy minor", bar = 2))
    }

    @Test
    fun noGrooveNamesASongOrItsArtist() {
        val names = SongsToLearn.all.flatMap { listOf(it.title, it.artist) } + PartyRiffs.all.filterNot { it.isBuiltIn }.flatMap { listOf(it.title, it.artist) }

        for (tab in GrooveTabs.all) for (name in names) assertFalse("$name in $tab", tab.contains(name, ignoreCase = true))
    }
}
