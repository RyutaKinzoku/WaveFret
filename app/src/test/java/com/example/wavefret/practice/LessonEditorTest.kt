package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LessonEditorTest {

    private val draft = Exercise(
        title = "Draft",
        tuning = BassTunings.STANDARD,
        tempoBpm = 90,
        notes = listOf(TabNote(0, 0), TabNote(1, 2), TabNote(2, 2)),
        noteOnsetsMillis = listOf(0L, 500L, 1_000L)
    )

    @Test
    fun changingANoteKeepsItsTiming() {
        val edited = LessonEditor(draft).changeNote(1, TabNote(0, 7)).lesson

        assertEquals(TabNote(0, 7), edited.notes[1])
        assertEquals(listOf(0L, 500L, 1_000L), edited.noteOnsetsMillis)
    }

    @Test
    fun deletingANoteRemovesItsTimingToo() {
        val edited = LessonEditor(draft).deleteNote(0).lesson

        assertEquals(listOf(TabNote(1, 2), TabNote(2, 2)), edited.notes)
        assertEquals(listOf(500L, 1_000L), edited.noteOnsetsMillis)
    }

    @Test
    fun theLastNoteCannotBeDeleted() {
        val editor = LessonEditor(draft).deleteNote(0).deleteNote(0)

        assertThrows(IllegalStateException::class.java) { editor.deleteNote(0) }
    }

    @Test
    fun insertedNotesGoHalfwayToTheNextNote() {
        val edited = LessonEditor(draft).insertNoteAfter(0, TabNote(0, 3)).lesson

        assertEquals(TabNote(0, 3), edited.notes[1])
        assertEquals(listOf(0L, 250L, 500L, 1_000L), edited.noteOnsetsMillis)
    }

    @Test
    fun noteInsertedAfterTheLastOneIsOneBeatLater() {
        // 90 BPM: one beat = 667 ms
        val edited = LessonEditor(draft).insertNoteAfter(2, TabNote(3, 0)).lesson

        assertEquals(1_667L, edited.noteOnsetsMillis!!.last())
    }

    @Test
    fun lessonsWithoutTimingStayWithoutTiming() {
        val untimed = draft.copy(noteOnsetsMillis = null)

        val edited = LessonEditor(untimed).insertNoteAfter(0, TabNote(0, 3)).deleteNote(2).lesson

        assertEquals(null, edited.noteOnsetsMillis)
        assertEquals(3, edited.noteCount)
    }

    @Test
    fun titleAndTempoCanBeChanged() {
        val edited = LessonEditor(draft).rename("  Blue Lantern  ").changeTempo(117).lesson

        assertEquals("Blue Lantern", edited.title)
        assertEquals(117, edited.tempoBpm)
    }

    @Test
    fun blankTitleIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { LessonEditor(draft).rename("   ") }
    }

    private val groove = draft.copy(
        noteOnsetsMillis = null,
        rhythm = LessonRhythm(noteBeats = listOf(1.0, 0.5, 1.0), restBeatsBefore = listOf(0.0, 0.5, 0.0))
    )

    @Test
    fun aRestCanBeAddedAfterANoteOfALessonWithoutRhythm() {
        val edited = LessonEditor(draft).setRestAfter(0, 1.5).lesson

        assertEquals(LessonRhythm(noteBeats = listOf(1.0, 1.0, 1.0), restBeatsBefore = listOf(0.0, 1.5, 0.0)), edited.rhythm)
    }

    @Test
    fun aRestAfterTheLastNoteEndsTheLesson() {
        val edited = LessonEditor(groove).setRestAfter(2, 2.0).lesson

        assertEquals(2.0, edited.rhythm!!.restBeatsAtEnd, 0.0)
    }

    @Test
    fun aNoteCanBeMadeShorterSoTheSilenceAfterItShows() {
        val edited = LessonEditor(groove).setNoteLength(0, 0.25).lesson

        assertEquals(listOf(0.25, 0.5, 1.0), edited.rhythm!!.noteBeats)
    }

    @Test
    fun deletingANoteLeavesARestWhereItWasSoLaterNotesKeepTheirBeat() {
        val edited = LessonEditor(groove).deleteNote(1).lesson

        assertEquals(LessonRhythm(noteBeats = listOf(1.0, 1.0), restBeatsBefore = listOf(0.0, 1.0)), edited.rhythm)
    }

    @Test
    fun anInsertedNoteLastsABeatWithoutARest() {
        val edited = LessonEditor(groove).insertNoteAfter(0, TabNote(0, 3)).lesson

        assertEquals(LessonRhythm(noteBeats = listOf(1.0, 1.0, 0.5, 1.0), restBeatsBefore = listOf(0.0, 0.0, 0.5, 0.0)), edited.rhythm)
    }

    @Test
    fun tappingAPhraseChangesOnlyItsNotes() {
        val lesson = Exercise("Riff", BassTunings.STANDARD, 100, List(4) { TabNote(0, it) }, rhythm = LessonRhythm(List(4) { 2.0 }, listOf(0.0, 1.0, 1.0, 1.0), 3.0, isGuess = true))

        val edited = LessonEditor(lesson).applyTappedRhythm(1, LessonRhythm(listOf(0.5, 0.5), listOf(0.0, 0.25))).lesson.rhythm

        assertEquals(LessonRhythm(listOf(2.0, 0.5, 0.5, 2.0), listOf(0.0, 1.0, 0.25, 1.0), 3.0, isGuess = true), edited)
    }

    @Test
    fun tappingEveryNoteLeavesNothingGuessed() {
        val lesson = Exercise("Riff", BassTunings.STANDARD, 100, List(2) { TabNote(0, it) }, rhythm = LessonRhythm(List(2) { 2.0 }, List(2) { 0.0 }, 3.0, isGuess = true))
        val tapped = LessonRhythm(listOf(0.5, 1.0), listOf(0.0, 0.5))

        assertEquals(tapped, LessonEditor(lesson).applyTappedRhythm(0, tapped).lesson.rhythm)
    }

    @Test
    fun aLessonWithoutARhythmGetsOneByTapping() {
        val lesson = Exercise("Riff", BassTunings.STANDARD, 100, List(3) { TabNote(0, it) })

        val edited = LessonEditor(lesson).applyTappedRhythm(0, LessonRhythm(listOf(0.5, 0.5), listOf(0.0, 0.5))).lesson.rhythm!!

        assertEquals(listOf(0.5, 0.5, 1.0), edited.noteBeats)
        assertEquals(true, edited.isGuess)
    }

    @Test
    fun editsAroundSeparateRestsKeepThem() {
        val rhythm = LessonRhythm.of(listOf(1.0, 2.0, 1.0), listOf(listOf(), listOf(0.5, 1.0), listOf()), end = listOf(1.0, 2.0))
        val editor = LessonEditor(Exercise("Rests", BassTunings.STANDARD, 80, List(3) { TabNote(0, it) }, rhythm = rhythm))

        assertEquals("the note becomes a rest among them", listOf(listOf(), listOf(0.5, 1.0, 2.0), listOf(1.0, 2.0)), editor.deleteNote(1).lesson.rhythm!!.rests)
        assertEquals(listOf(listOf(), listOf(), listOf(0.5, 1.0), listOf(), listOf(1.0, 2.0)), editor.insertNoteAfter(0, TabNote(0, 9)).lesson.rhythm!!.rests)
        assertEquals(listOf(listOf(), listOf(0.5, 1.0), listOf(1.0, 2.0)), editor.tieToPrevious(2).lesson.rhythm!!.rests)
        assertEquals("one length, one rest", listOf(4.0), editor.setRestAfter(2, 4.0).lesson.rhythm!!.rests.last())
    }

    @Test
    fun aLengthThatNoLongerFitsItsRestsIsOneRest() {
        val rhythm = LessonRhythm.of(listOf(1.0), listOf(listOf(0.5, 1.0)), end = listOf())

        assertEquals(listOf(listOf(3.0), listOf()), rhythm.copy(restBeatsBefore = listOf(3.0)).rests)
    }
}
