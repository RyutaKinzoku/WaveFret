package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.songimport.FretboardPositionFinder
import kotlin.math.abs

/**
 * Writes a song by tapping where its notes go, on a tab or on a staff. A
 * tap after the last note adds one; a tap on another note selects it; a tap
 * in the selected note's own column moves it there. Every step returns a
 * new writer, and can be undone. Rests are selected, given a length and
 * deleted like notes.
 *
 * @property lesson The song so far. Type: Exercise
 * @property selectedIndex Note the next choice changes. Type: Int
 * @property noteBeats Length of the selected note or rest, and of the next one, in beats. Type: Double
 * @property addsToChord Whether a tap on another string joins the selected note instead of moving it. Type: Boolean
 * @property selectedRest The selected rest, by the note it comes before (one past the last for a rest at the end), or null when a note is selected. Type: Int?
 * @property selectedRestPart Which one it is of the rests there, 0 being the first. Type: Int
 * @property emptyBarEnd Where the added bar that is being filled ends, in beats, or null for none: what is written there takes the place of its silence, so the bars after it stay. Type: Double?
 * @param emptyBeats How much of that bar is still silent, at its end. Type: Double
 * @param toneIndex Which of a chord's notes was touched last, lowest first. Type: Int
 * @param writtenStep Line or space the selected note was put on, or null to leave it to the staff. Type: Int?
 * @param previous The writer before the latest edit, or null at the start. Type: LessonWriter?
 */
data class LessonWriter(
    val lesson: Exercise,
    val selectedIndex: Int = 0,
    val noteBeats: Double = lesson.rhythm?.noteBeats?.getOrNull(selectedIndex) ?: NoteValue.QUARTER.beats,
    val addsToChord: Boolean = false,
    val selectedRest: Int? = null,
    val selectedRestPart: Int = 0,
    val emptyBarEnd: Double? = null,
    private val emptyBeats: Double = 0.0,
    private val toneIndex: Int = 0,
    private val writtenStep: Int? = null,
    private val previous: LessonWriter? = null
) {
    private val editor get() = LessonEditor(lesson)
    private val positionFinder get() = FretboardPositionFinder(lesson.tuning)

    /** The selected note's part that a fret or a sign changes. Type: TabNote */
    val selectedTone: TabNote get() = lesson.notes[selectedIndex].allTones.let { it[toneIndex.coerceIn(it.indices)] }

    /** Whether the selected note goes on sounding from the one before it: the same pitches with no rest between. Type: Boolean */
    val canTie: Boolean
        get() {
            val rhythm = lesson.rhythm ?: return false
            if (selectedRest != null || selectedIndex == 0 || rhythm.restBeatsBefore[selectedIndex] > 0.0) return false
            return pitchesOf(selectedIndex) == pitchesOf(selectedIndex - 1)
        }

    /** Length of the next note or rest: a tied length isn't repeated, only its longest symbol. Type: Double */
    private val nextBeats: Double get() = NoteSymbol.spelling(noteBeats).let { if (it.size > 1) it.maxOf(NoteSymbol::beats) else noteBeats }

    /** Place of the selected note or rest among the lesson's notes and rests. Type: Int */
    val selectedSlot: Int
        get() = LessonTimeline(lesson).events.indexOfFirst { event ->
            when (event) {
                is LessonTimeline.RestEvent -> event.before == selectedRest && event.part == selectedRestPart
                is LessonTimeline.NoteEvent -> selectedRest == null && event.noteIndex == selectedIndex
            }
        }

    /** What is still silent of the added bar, or null when it is full or none was added. Type: LessonTimeline.RestEvent? */
    private val emptyPart: LessonTimeline.RestEvent?
        get() = emptyBarEnd?.takeIf { emptyBeats > ROUNDING_BEATS }?.let { end -> restEndingAt(end)?.takeIf { abs(it.beats - emptyBeats) < ROUNDING_BEATS } }

    /** Whether some of the added bar is still silent. Type: Boolean */
    val hasEmptyPart: Boolean get() = emptyPart != null

    /** Whether the selected note or rest is in the added bar. Type: Boolean */
    private val isInAddedBar: Boolean
        get() {
            val barEnd = emptyBarEnd ?: return false
            val barBeats = lesson.rhythm?.barBeats ?: return false
            val start = LessonTimeline(lesson).events[selectedSlot].startBeat
            return start > barEnd - barBeats - ROUNDING_BEATS && start < barEnd - ROUNDING_BEATS
        }

    /** Silence left for what is written in the added bar, or null when it is full or the selection is elsewhere. Type: Double? */
    private val room: Double? get() = emptyPart?.beats?.takeIf { isInAddedBar }

    /** Whether the silence of the added bar is selected: the next note goes there. Type: Boolean */
    val isEmptyBarSelected: Boolean get() = emptyPart?.let { it.before == selectedRest && it.part == selectedRestPart } ?: false

    /** Whether there is an edit to undo. Type: Boolean */
    val canUndo: Boolean get() = previous != null

    /**
     * @param noteIndex Note to select. Type: Int
     * @return A writer with it selected and its length chosen. Type: LessonWriter
     */
    fun select(noteIndex: Int): LessonWriter =
        copy(selectedIndex = noteIndex, selectedRest = null, toneIndex = 0, writtenStep = null, noteBeats = lesson.rhythm?.noteBeats?.get(noteIndex) ?: noteBeats)

    /**
     * @param place Where the player tapped. Type: StaffPlace
     * @return A writer with what that means; unchanged for a pitch the bass doesn't have. Type: LessonWriter
     */
    fun tap(place: StaffPlace): LessonWriter {
        val empty = emptyPart
        if (place.restBefore != null && place.restBefore == empty?.before && place.restPart == empty.part) {
            return positionOf(place)?.let { fillEmptyPart(empty, it, nextBeats).copy(writtenStep = place.step) } ?: this
        }
        if (place.restBefore != null) return selectRest(place.restBefore, place.restPart)
        if (place.noteIndex != null && (place.noteIndex != selectedIndex || selectedRest != null)) return select(place.noteIndex)
        val tapped = positionOf(place) ?: return this
        val writer = when {
            place.noteIndex == null -> append(tapped)
            addsToChord -> toggleTone(tapped)
            else -> edited(editor.changeNote(selectedIndex, tapped)).copy(toneIndex = 0)
        }
        return writer.copy(writtenStep = place.step)
    }

    /**
     * @param fret Fret for the selected note. Type: Int
     * @return A writer with it there. Type: LessonWriter
     */
    fun chooseFret(fret: Int): LessonWriter = replaceTone(selectedTone.copy(fret = fret))

    /**
     * Puts a sign on the line or space the selected note is written on.
     *
     * @param accidental The sign. Type: StaffPitch.Accidental
     * @return A writer with the note raised, lowered or plain. Type: LessonWriter
     */
    fun chooseAccidental(accidental: StaffPitch.Accidental): LessonWriter {
        val step = writtenPitch().step
        val midi = StaffPitch.midiAt(step, accidental)
        val place = placesOf(midi).find { it.stringIndex == selectedTone.stringIndex } ?: positionOf(midi)
        return place?.let { replaceTone(it).copy(writtenStep = step) } ?: this
    }

    /** @return Every place on the neck for the selected note's pitch, lowest string first; none on a string the chord already uses. Type: List<TabNote> */
    fun places(): List<TabNote> {
        val taken = (lesson.notes[selectedIndex].allTones - selectedTone).map { it.stringIndex }
        return placesOf(pitchOf(selectedTone)).filter { it.stringIndex !in taken }
    }

    /**
     * @param stringIndex String to play the selected note on. Type: Int
     * @return A writer with the same pitch there; unchanged if that string doesn't have it. Type: LessonWriter
     */
    fun chooseString(stringIndex: Int): LessonWriter = places().find { it.stringIndex == stringIndex }?.let(::replaceTone) ?: this

    /** @return Symbols that write the selected note's or rest's length, in order; several are tied. Type: List<NoteSymbol> */
    fun writtenLength(): List<NoteSymbol> = StaffScore(lesson).pieces[selectedSlot].map { it.symbol }

    /**
     * @param tone A single note. Type: TabNote
     * @return Its pitch, as a MIDI note number. Type: Int
     */
    private fun pitchOf(tone: TabNote): Int = positionFinder.openStringMidiNumbers()[tone.stringIndex] + tone.fret

    /**
     * @param noteIndex A note or chord. Type: Int
     * @return Its pitches, lowest first. Type: List<Int>
     */
    private fun pitchesOf(noteIndex: Int): List<Int> = lesson.notes[noteIndex].allTones.map(::pitchOf).sorted()

    /**
     * Keeps to the line or space the player chose: a flat D is the same key
     * as a sharp C, which the staff may prefer, but its natural is a D.
     *
     * @return How the selected note is written. Type: StaffPitch
     */
    fun writtenPitch(): StaffPitch {
        val midi = pitchOf(selectedTone)
        val asChosen = writtenStep?.let { step ->
            (listOf(null) + StaffPitch.Accidental.entries).firstOrNull { StaffPitch.midiAt(step, it) == midi }.let { StaffPitch(step, it) }
        }?.takeIf { StaffPitch.midiAt(it.step, it.accidental) == midi }
        return asChosen ?: StaffScore(lesson).heads[selectedIndex].first { StaffPitch.midiAt(it.step, it.accidental) == midi }
    }

    /**
     * @param beats Length for the selected note or rest, and for what is added next, in beats. Type: Double
     * @return A writer using it. Type: LessonWriter
     */
    fun chooseLength(beats: Double): LessonWriter {
        if (isEmptyBarSelected) return copy(noteBeats = beats)
        val length = room?.let { minOf(beats, LessonTimeline(lesson).events[selectedSlot].beats + it) } ?: beats
        val changed = selectedRest?.let { editor.setRestsAfter(it - 1, restsAt(it).replaced(selectedRestPart, length)) } ?: editor.setNoteLength(selectedIndex, length)
        return keepingBarsInPlace(edited(changed)).copy(noteBeats = length)
    }

    /** The chosen length when one symbol writes it, or null. Type: NoteSymbol? */
    val chosenSymbol: NoteSymbol? get() = NoteSymbol.spelling(noteBeats).singleOrNull()?.takeIf { abs(it.beats - noteBeats) < ROUNDING_BEATS }

    /** Whether the chosen length is one of three in the time of two. Type: Boolean */
    val isTriplet: Boolean get() = chosenSymbol?.isTriplet ?: false

    /**
     * @param symbol Length for the selected note or rest, and for what is added next; it stays in a triplet if it can. Type: NoteSymbol
     * @return A writer using it. Type: LessonWriter
     */
    fun chooseSymbol(symbol: NoteSymbol): LessonWriter = chooseLength(symbol.copy(isTriplet = isTriplet && symbol.fitsInTriplet).beats)

    /** @return A writer with the chosen length put in a triplet or taken out; unchanged if it has none. Type: LessonWriter */
    fun toggleTriplet(): LessonWriter = chosenSymbol?.takeIf { it.fitsInTriplet }?.let { chooseLength(it.copy(isTriplet = !it.isTriplet).beats) } ?: this

    /** Whether the bar being written can be repeated at the end. Type: Boolean */
    val canCopyBar: Boolean get() = BarRepeater(lesson).canRepeat

    /** @return A writer with the bar of the selected note or rest again at the end, its copy selected; unchanged if it can't be. Type: LessonWriter */
    fun copyBar(): LessonWriter {
        if (!canCopyBar) return this
        val copy = BarRepeater(lesson).repeat(selectedSlot)
        val longer = edited(LessonEditor(copy.lesson))
        return copy.firstNote?.let(longer::select) ?: longer.selectRest(lesson.noteCount, longer.restsAt(lesson.noteCount).lastIndex)
    }

    /** Whether an empty bar can go before the selected one. Type: Boolean */
    val canAddEmptyBarBefore: Boolean get() = BarInserter(lesson).canInsertBefore(selectedSlot)

    /** @return A writer with an empty bar before that of the selected note or rest, ready to be filled; unchanged if it can't be. Type: LessonWriter */
    fun addEmptyBarBefore(): LessonWriter = if (canAddEmptyBarBefore) addEmptyBar(isAfter = false) else this

    /** @return A writer with an empty bar after that of the selected note or rest, ready to be filled; unchanged if it can't be. Type: LessonWriter */
    fun addEmptyBarAfter(): LessonWriter = if (BarInserter(lesson).canInsert) addEmptyBar(isAfter = true) else this

    /**
     * @param isAfter Whether it goes after the selected bar instead of before. Type: Boolean
     * @return A writer with the empty bar selected. Type: LessonWriter
     */
    private fun addEmptyBar(isAfter: Boolean): LessonWriter {
        val (longer, emptyBar) = BarInserter(lesson).insert(selectedSlot, isAfter)
        return edited(LessonEditor(longer)).fillingUpTo(emptyBar.startBeat + emptyBar.beats).copy(noteBeats = nextBeats)
    }

    /**
     * @param barEnd Where a bar that ends in silence ends, in beats. Type: Double
     * @return A writer that goes on filling it, its silence selected; unchanged if there is none. Type: LessonWriter
     */
    fun fillingUpTo(barEnd: Double): LessonWriter {
        val empty = restEndingAt(barEnd) ?: return this
        return copy(emptyBarEnd = barEnd, emptyBeats = empty.beats).selectRest(empty.before, empty.part).copy(noteBeats = noteBeats)
    }

    /**
     * @param beat A moment in the song, in beats. Type: Double
     * @return The rest that ends then, or null. Type: LessonTimeline.RestEvent?
     */
    private fun restEndingAt(beat: Double): LessonTimeline.RestEvent? = LessonTimeline(lesson).rests.find { abs(it.startBeat + it.beats - beat) < ROUNDING_BEATS }

    /**
     * @param empty What is still silent of the added bar. Type: LessonTimeline.RestEvent
     * @param note Note to put at its start. Type: TabNote
     * @param beats How long it should last; no longer than the room there is. Type: Double
     * @return A writer with it selected and that much less silence. Type: LessonWriter
     */
    private fun fillEmptyPart(empty: LessonTimeline.RestEvent, note: TabNote, beats: Double): LessonWriter {
        val length = minOf(beats, empty.beats)
        val left = listOf(empty.beats - length).filter { it > ROUNDING_BEATS }
        val rests = restsAt(empty.before)
        val longer = editor.insertNoteAfter(empty.before - 1, note).lesson
        val rhythm = longer.rhythm?.let { rhythm ->
            val spaced = rhythm.rests.replaced(empty.before, rests.take(empty.part)).replaced(empty.before + 1, left + rests.drop(empty.part + 1))
            rhythm.with(rhythm.noteBeats.replaced(empty.before, length), spaced)
        }
        return edited(LessonEditor(longer.copy(rhythm = rhythm)))
            .copy(selectedIndex = empty.before, selectedRest = null, toneIndex = 0, writtenStep = null, noteBeats = length, emptyBarEnd = emptyBarEnd, emptyBeats = left.sum())
    }

    /**
     * What an edit in the added bar makes longer or shorter is taken from
     * its silence, or given back to it.
     *
     * @param next Result of an edit of this writer. Type: LessonWriter
     * @return It with the bars after the added one where they were, as long as there is silence left. Type: LessonWriter
     */
    private fun keepingBarsInPlace(next: LessonWriter): LessonWriter {
        val barEnd = emptyBarEnd?.takeIf { isInAddedBar } ?: return next
        val added = LessonTimeline(next.lesson).totalBeats - LessonTimeline(lesson).totalBeats
        val left = (emptyPart?.beats ?: 0.0) - added
        if (abs(added) < ROUNDING_BEATS || left < -ROUNDING_BEATS) return next
        val after = LessonTimeline(next.lesson)
        val endNow = barEnd + added
        val empty = after.rests.takeIf { emptyPart != null }?.find { abs(it.startBeat + it.beats - endNow) < ROUNDING_BEATS }
        // In a full bar the silence goes right before what follows the bar
        val following = after.events.find { it.startBeat > endNow - ROUNDING_BEATS }
        val before = empty?.before ?: when (following) {
            is LessonTimeline.NoteEvent -> following.noteIndex
            is LessonTimeline.RestEvent -> following.before
            null -> next.lesson.noteCount
        }
        val rests = next.restsAt(before)
        val part = empty?.part ?: (following as? LessonTimeline.RestEvent)?.part ?: rests.size
        val spaced = rests.take(part) + listOf(left).filter { it > ROUNDING_BEATS } + rests.drop(if (empty == null) part else part + 1)
        return next.copy(lesson = LessonEditor(next.lesson).setRestsAfter(before - 1, spaced).lesson, emptyBarEnd = barEnd, emptyBeats = left.coerceAtLeast(0.0))
    }

    /**
     * @param fifths Sharps of the key signature, or flats when negative. Type: Int
     * @return A writer with it beside the first clef, until a bar has its own; no note changes. Type: LessonWriter
     */
    fun chooseKey(fifths: Int): LessonWriter {
        val bars = BarLines(lesson)
        // One written on the first bar, as when the meter changes, would win over it
        val notes = lesson.notes.mapIndexed { index, note ->
            val opensTheSong = note.notation.keyFifths != null && bars.barOf(index)?.let(bars::startOf) == 0.0
            if (opensTheSong) note.copy(notation = note.notation.copy(keyFifths = null)) else note
        }
        return edited(LessonEditor(lesson.copy(keyFifths = fifths, notes = notes)))
    }

    /** @return A writer with a new note before everything else, selected. Type: LessonWriter */
    fun addFirstNote(): LessonWriter {
        val plucked = LessonEditor(lesson).setArrival(0, null)
        val longer = plucked.insertNoteAfter(-1, TabNote(selectedTone.stringIndex, selectedTone.fret)).lesson
        val rhythm = longer.rhythm?.let { it.with(it.noteBeats.replaced(0, nextBeats), it.rests.replaced(0, emptyList()).replaced(1, restsAt(0))) }
        return edited(LessonEditor(longer.copy(rhythm = rhythm))).select(0)
    }

    /** @return A writer with the next note after the selected note or rest, on the same string and fret until it is moved. Type: LessonWriter */
    fun addNote(): LessonWriter {
        val length = if (selectedRest == null || isEmptyBarSelected) nextBeats else lesson.rhythm?.noteBeats?.get(selectedIndex) ?: nextBeats
        emptyPart?.takeIf { it.slot - selectedSlot in 0..1 }?.let { return fillEmptyPart(it, TabNote(selectedTone.stringIndex, selectedTone.fret), length) }
        return addNoteBetween(room?.let { minOf(length, it) } ?: length)
    }

    /**
     * @param length How long it lasts, in beats. Type: Double
     * @return A writer with a new note between the selected note or rest and the next. Type: LessonWriter
     */
    private fun addNoteBetween(length: Double): LessonWriter {
        val newIndex = selectedRest ?: (selectedIndex + 1)
        // The rests up to the selected one now come before the new note
        val (restsBefore, restsAfter) = selectedRest?.let { restsAt(it).run { take(selectedRestPart + 1) to drop(selectedRestPart + 1) } } ?: (emptyList<Double>() to restsAt(newIndex))
        val note = TabNote(selectedTone.stringIndex, selectedTone.fret)
        val longer = editor.insertNoteAfter(newIndex - 1, note).lesson
        val rhythm = longer.rhythm?.let { rhythm ->
            rhythm.with(rhythm.noteBeats.replaced(newIndex, length), rhythm.rests.replaced(newIndex, restsBefore).replaced(newIndex + 1, restsAfter))
        }
        return keepingBarsInPlace(edited(LessonEditor(longer.copy(rhythm = rhythm))))
            .copy(selectedIndex = newIndex, selectedRest = null, toneIndex = 0, writtenStep = null, noteBeats = length)
    }

    /** @return A writer with a rest of the chosen length right after the selected note or rest, selected. Type: LessonWriter */
    fun addRest(): LessonWriter {
        val restIndex = selectedRest ?: (selectedIndex + 1)
        // In an empty bar it goes before what is still silent
        val part = if (selectedRest == null) 0 else if (isEmptyBarSelected) selectedRestPart else selectedRestPart + 1
        val beats = room?.let { minOf(nextBeats, it) } ?: nextBeats
        val rests = restsAt(restIndex).toMutableList().also { it.add(part, beats) }
        return keepingBarsInPlace(edited(editor.setRestsAfter(restIndex - 1, rests))).copy(selectedRest = restIndex, selectedRestPart = part, noteBeats = beats)
    }

    /** @return A writer with a rest of the chosen length before the first note, selected. Type: LessonWriter */
    fun addFirstRest(): LessonWriter =
        edited(editor.setRestsAfter(-1, listOf(nextBeats) + restsAt(0))).copy(selectedRest = 0, selectedRestPart = 0, selectedIndex = 0, toneIndex = 0, writtenStep = null, noteBeats = nextBeats)

    /** @return A writer with the selected note tied to the one before: one pluck as long as both; unchanged if it can't be. Type: LessonWriter */
    fun tie(): LessonWriter = if (canTie) edited(editor.tieToPrevious(selectedIndex)).select(selectedIndex - 1) else this

    /**
     * @param arrival A way to reach the selected note. Type: Arrival
     * @return Whether the note before it can lead there. Type: Boolean
     */
    fun canArrive(arrival: Arrival): Boolean = selectedRest == null && lesson.canArriveAt(selectedIndex, arrival)

    /**
     * @param arrival A way to reach the selected note without a pluck. Type: Arrival
     * @return A writer with it reached that way, or plucked again if it already was; unchanged if it can't be. Type: LessonWriter
     */
    fun toggleArrival(arrival: Arrival): LessonWriter =
        if (canArrive(arrival)) edited(editor.setArrival(selectedIndex, arrival.takeIf { it != lesson.arrivalAt(selectedIndex) })) else this

    /**
     * @param notation What to write on the selected note and its bar. Type: Notation
     * @return A writer with it written, or this one if it already was. Type: LessonWriter
     */
    fun write(notation: Notation): LessonWriter = if (notation == editor.notationAt(selectedIndex)) this else edited(editor.setNotation(selectedIndex, notation))

    /**
     * @param restIndex Note the rest comes before, one past the last for a rest at the end. Type: Int
     * @param part Which one of the rests there. Type: Int
     * @return A writer with it selected and its length chosen. Type: LessonWriter
     */
    private fun selectRest(restIndex: Int, part: Int): LessonWriter = copy(
        selectedRest = restIndex, selectedRestPart = part, selectedIndex = (restIndex - 1).coerceAtLeast(0), toneIndex = 0, writtenStep = null,
        noteBeats = restsAt(restIndex)[part]
    )

    /**
     * @param restIndex Note the rest comes before, one past the last for a rest at the end. Type: Int
     * @return Length of each rest there, in beats. Type: List<Double>
     */
    private fun restsAt(restIndex: Int): List<Double> = lesson.rhythm?.rests?.get(restIndex).orEmpty()

    /**
     * @param index Which one to change. Type: Int
     * @param value What it becomes. Type: T
     * @return A list with it changed. Type: List<T>
     */
    private fun <T> List<T>.replaced(index: Int, value: T): List<T> = toMutableList().also { it[index] = value }

    /**
     * @param beatsPerBar Beats in each bar, the 6 of 6/8. Type: Int
     * @param beatUnit What they are, the 8 of 6/8. Type: Int
     * @return A writer with the bars drawn that way. Type: LessonWriter
     */
    fun chooseMeter(beatsPerBar: Int, beatUnit: Int): LessonWriter {
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount)
        val inNewBars = rhythm.copy(pickupBeats = 0.0).copy(beatsPerBar = beatsPerBar, beatUnit = beatUnit)
        return edited(LessonEditor(lesson.copy(rhythm = inNewBars.copy(pickupBeats = rhythm.pickupBeats.mod(requireNotNull(inNewBars.barBeats))))))
    }

    /** @return A writer without the selected note or rest; the only note stays. Type: LessonWriter */
    fun delete(): LessonWriter {
        if (isEmptyBarSelected && emptyBeats < (lesson.rhythm?.barBeats ?: 0.0) - ROUNDING_BEATS) return deleteBeforeEmptyPart()
        selectedRest?.let { restIndex ->
            val left = restsAt(restIndex).filterIndexed { part, _ -> part != selectedRestPart }
            val without = edited(editor.setRestsAfter(restIndex - 1, left))
            val shorter = if (isEmptyBarSelected) without else keepingBarsInPlace(without)
            // What took its place is the silence of the added bar
            if (shorter.emptyPart?.slot == selectedSlot) return shorter.emptyBarEnd?.let(shorter::fillingUpTo) ?: shorter
            val beside = if (left.isEmpty()) shorter.select(selectedIndex) else shorter.selectRest(restIndex, (selectedRestPart - 1).coerceAtLeast(0))
            // The first of the added bar: what comes next is selected, to go on in the same bar
            return if (isInAddedBar && shorter.emptyBarEnd != null && !beside.isInAddedBar) shorter.selectSlot(selectedSlot) else beside
        }
        if (lesson.noteCount == 1) return this
        if (isInAddedBar) return if (endsTheAddedBar) deleteIntoEmptyPart() else deleteIntoRest()
        return edited(editor.deleteNote(selectedIndex)).copy(selectedIndex = (selectedIndex - 1).coerceAtLeast(0), toneIndex = 0)
    }

    /** Whether only silence follows the selected note in the added bar. Type: Boolean */
    private val endsTheAddedBar: Boolean
        get() {
            val selected = LessonTimeline(lesson).events[selectedSlot]
            return abs(selected.startBeat + selected.beats + (emptyPart?.beats ?: 0.0) - (emptyBarEnd ?: return false)) < ROUNDING_BEATS
        }

    /** @return A writer with the time of the selected note, the last of the added bar, silent again and selected. Type: LessonWriter */
    private fun deleteIntoEmptyPart(): LessonWriter {
        val silence = LessonTimeline(lesson).events[selectedSlot].beats + (emptyPart?.beats ?: 0.0)
        val rests = restsAt(selectedIndex) + silence + restsAt(selectedIndex + 1).drop(if (emptyPart == null) 0 else 1)
        val shorter = edited(LessonEditor(editor.deleteNote(selectedIndex).lesson).setRestsAfter(selectedIndex - 1, rests))
        return emptyBarEnd?.let(shorter::fillingUpTo) ?: shorter
    }

    /** @return A writer with a rest in place of the selected note, selected, so that writing goes on in the same bar. Type: LessonWriter */
    private fun deleteIntoRest(): LessonWriter {
        val before = restsAt(selectedIndex)
        val rests = before + LessonTimeline(lesson).events[selectedSlot].beats + restsAt(selectedIndex + 1)
        return edited(LessonEditor(editor.deleteNote(selectedIndex).lesson).setRestsAfter(selectedIndex - 1, rests)).selectRest(selectedIndex, before.size)
    }

    /**
     * @param slot Place among the lesson's notes and rests. Type: Int
     * @return A writer with what is there selected. Type: LessonWriter
     */
    private fun selectSlot(slot: Int): LessonWriter = when (val event = LessonTimeline(lesson).events[slot]) {
        is LessonTimeline.NoteEvent -> select(event.noteIndex)
        is LessonTimeline.RestEvent -> selectRest(event.before, event.part)
    }

    /** @return A writer without the note or rest just before the selected silence of the added bar. Type: LessonWriter */
    private fun deleteBeforeEmptyPart(): LessonWriter {
        val last = selectSlot(selectedSlot - 1)
        val shorter = last.delete()
        return if (shorter === last) this else shorter.copy(previous = this)
    }

    /** @return The writer before the latest edit. Type: LessonWriter */
    fun undo(): LessonWriter = previous ?: this

    /**
     * @param editedLesson Result of an edit. Type: LessonEditor
     * @return A writer holding it, able to go back; an edit that moves the bars ends the filling of one. Type: LessonWriter
     */
    fun edited(editedLesson: LessonEditor): LessonWriter {
        if (editedLesson.lesson == lesson) return this
        val keepsBars = editedLesson.lesson.rhythm?.barBeats == lesson.rhythm?.barBeats &&
            abs(LessonTimeline(editedLesson.lesson).totalBeats - LessonTimeline(lesson).totalBeats) < ROUNDING_BEATS
        return copy(
            lesson = editedLesson.lesson, selectedIndex = selectedIndex.coerceAtMost(editedLesson.lesson.noteCount - 1),
            emptyBarEnd = emptyBarEnd.takeIf { keepsBars }, previous = this
        )
    }

    /**
     * @param note Note to add at the end. Type: TabNote
     * @return A writer with it selected; a rest at the end stays before it. Type: LessonWriter
     */
    private fun append(note: TabNote): LessonWriter {
        val last = lesson.noteCount - 1
        val longer = editor.insertNoteAfter(last, note).lesson
        val rhythm = longer.rhythm?.let { rhythm ->
            rhythm.with(rhythm.noteBeats.dropLast(1) + nextBeats, rhythm.rests.dropLast(2) + listOf(rhythm.rests.last(), emptyList()))
        }
        return edited(LessonEditor(longer.copy(rhythm = rhythm))).copy(selectedIndex = last + 1, selectedRest = null, toneIndex = 0, noteBeats = nextBeats)
    }

    /**
     * @param tone Note to add to the selected one, or to leave out if its string is already in it. Type: TabNote
     * @return A writer with the chord. Type: LessonWriter
     */
    private fun toggleTone(tone: TabNote): LessonWriter {
        val tones = lesson.notes[selectedIndex].allTones
        val others = tones.filter { it.stringIndex != tone.stringIndex }
        if (others.isEmpty()) return replaceTone(tone)
        return withTones(if (others.size == tones.size) others + tone else others, tone.stringIndex)
    }

    /**
     * @param tone What the selected tone becomes. Type: TabNote
     * @return A writer with it, unless its string is already taken in the chord. Type: LessonWriter
     */
    private fun replaceTone(tone: TabNote): LessonWriter {
        val others = lesson.notes[selectedIndex].allTones - selectedTone
        return if (others.any { it.stringIndex == tone.stringIndex }) this else withTones(others + tone, tone.stringIndex)
    }

    /**
     * @param tones Every note to pluck together. Type: List<TabNote>
     * @param touchedString String of the one just touched. Type: Int
     * @return A writer with them as the selected note. Type: LessonWriter
     */
    private fun withTones(tones: List<TabNote>, touchedString: Int): LessonWriter {
        val sorted = tones.sortedBy { it.stringIndex }
        return edited(editor.changeNote(selectedIndex, sorted.first().copy(chordTones = sorted.drop(1))))
            .copy(toneIndex = sorted.indexOfFirst { it.stringIndex == touchedString }.coerceAtLeast(0))
    }

    /**
     * @param place Where the player tapped. Type: StaffPlace
     * @return Where that note is played: on a new string open, on a staff near the note before. Type: TabNote?
     */
    private fun positionOf(place: StaffPlace): TabNote? {
        place.stringIndex?.let { return TabNote(it, if (it == selectedTone.stringIndex) selectedTone.fret else 0) }
        return place.step?.let { positionOf(StaffPitch.midiAt(it, keyAt(place).accidentalAt(it))) }
    }

    /**
     * @param place Where the player tapped; after the last note if on no column. Type: StaffPlace
     * @return The key signature that holds there. Type: KeySignature
     */
    private fun keyAt(place: StaffPlace): KeySignature {
        val timeline = LessonTimeline(lesson)
        val rest = timeline.rests.find { it.before == place.restBefore && it.part == place.restPart }
        return lesson.keyMap.keyAt((place.noteIndex?.let(timeline::noteStartBeat) ?: rest?.startBeat ?: timeline.totalBeats) + ROUNDING_BEATS)
    }

    /**
     * @param midiNumber Pitch as it sounds. Type: Int
     * @return Where to play it near the selected note, or null if the bass can't. Type: TabNote?
     */
    private fun positionOf(midiNumber: Int): TabNote? {
        // Low frets first: that is where a beginner reads
        return placesOf(midiNumber).minByOrNull { it.fret }
    }

    /**
     * @param midiNumber Pitch as it sounds. Type: Int
     * @return Every place on the neck that has it, lowest string first. Type: List<TabNote>
     */
    private fun placesOf(midiNumber: Int): List<TabNote> = positionFinder.openStringMidiNumbers().mapIndexedNotNull { stringIndex, open ->
        (midiNumber - open).takeIf { it in 0..positionFinder.highestFret }?.let { TabNote(stringIndex, it) }
    }

    companion object {
        private const val ROUNDING_BEATS = 1e-3
        private const val USUAL_TEMPO_BPM = 80
        private const val USUAL_BEATS_PER_BAR = 4

        /**
         * @param title Name to start with. Type: String
         * @return A song of one open string, to write from. Type: Exercise
         */
        fun newSong(title: String): Exercise = Exercise(
            title, BassTunings.STANDARD, USUAL_TEMPO_BPM, listOf(TabNote(0, 0)),
            rhythm = LessonRhythm.oneBeatPerNote(1).copy(beatsPerBar = USUAL_BEATS_PER_BAR)
        )
    }
}
