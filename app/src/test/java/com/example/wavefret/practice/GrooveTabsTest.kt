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
        Triple("Long notes", 4, "A F C G A"),
        Triple("Steady eighths", 4, "A G F G A"),
        Triple("Twelve-bar blues", 4, "A A A A D D A A E D A A"),
        Triple("Slow minor groove", 4, "D D A G D"),
        Triple("String skipping", 4, "E A G E E"),
        Triple("Short fast notes", 4, "D C A# A D"),
        Triple("Show-tune two-beat", 4, "C A D G C"),
        Triple("Minor swing walk", 4, "D G A D G D"),
        Triple("Walking through fourths", 4, "A D G C F B E A"),
        Triple("Broken chords in three", 3, "A F C G A"),
        Triple("Fast minor waltz", 3, "E C D B E"),
        Triple("Roots with fills", 4, "D A B G D"),
        Triple("Loud rock roots", 4, "E A G C E"),
        Triple("Tight and muted", 4, "E D C D E"),
        Triple("Latin one-four-five", 4, "C F G F C"),
        Triple("Celebration waltz", 3, "A D E A A D E A")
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

    @Test
    fun noGrooveNamesASongOrItsArtist() {
        val names = SongsToLearn.all.flatMap { listOf(it.title, it.artist) } + PartyRiffs.all.filterNot { it.isBuiltIn }.flatMap { listOf(it.title, it.artist) }

        for (tab in GrooveTabs.all) for (name in names) assertFalse("$name in $tab", tab.contains(name, ignoreCase = true))
    }
}
