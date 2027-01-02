package com.example.wavefret.practice

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PointF
import android.os.Bundle
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.OverScroller
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.withClip
import com.google.android.material.color.MaterialColors
import kotlin.math.abs

/**
 * Draws the exercise as a horizontally scrolling bass tab: one line per
 * string, a fixed playhead, each note as a fret number colored by its
 * [TabNoteStatus], and each rest of the lesson's rhythm as standard rest
 * symbols in its own slot. All geometry comes from the tested
 * [TabStaffLayout] and [LessonTimeline]; this class only paints, so it is
 * verified on-device.
 *
 * With [showsStaff] the same lesson is written as notes on a bass-clef
 * staff instead, each in the slot it has in the tab; [StaffPainter] draws
 * it from the tested [StaffScore].
 *
 * In tempo mode a [playheadPositionProvider] is set and the view redraws
 * every frame from it, so scrolling is smooth between audio buffers.
 */
class TabStaffView @JvmOverloads constructor(
    context: Context,
    attributeSet: AttributeSet? = null
) : View(context, attributeSet) {

    private val density = resources.displayMetrics.density
    private val stringLinePaint = strokePaint(com.google.android.material.R.attr.colorOutlineVariant, STRING_LINE_WIDTH_DP)
    private val playheadPaint = strokePaint(androidx.appcompat.R.attr.colorPrimary, PLAYHEAD_WIDTH_DP)
    private val noteBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fretNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, FRET_TEXT_SIZE_SP, resources.displayMetrics)
        isFakeBoldText = true
    }

    private val stringNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, STRING_NAME_TEXT_SIZE_SP, resources.displayMetrics)
    }

    private val stringNamePainter = StringNamePainter(context)

    /** Room on the left for the strings' names, which notes pass behind. */
    private var namesWidth = 0f
    private var playheadX = 0f

    private val restPainter = RestPainter(context)
    private val arrivalPainter = ArrivalPainter()
    private val barNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@TabStaffView, com.google.android.material.R.attr.colorOnSurfaceVariant)
        textAlign = Paint.Align.CENTER
        textSize = BAR_NUMBER_TEXT_SIZE_DP * density
    }

    /** Draws every note at once, without a playhead, instead of scrolling; for a few notes to read. Type: Boolean */
    var showsWholeLesson = false
        set(value) {
            field = value
            tabStaffLayout = null
            invalidate()
        }

    private var mustShowSelected = true

    /** Writes the lesson as notes on a staff instead of tab; as the player last chose, to begin with. Type: Boolean */
    var showsStaff = NotationPreference(context).showsStaff
        set(value) {
            field = value
            mustShowSelected = true
            tabStaffLayout = null
            exercise?.let(::prepareSigns)
            invalidate()
        }

    /** Called with where the lesson was tapped, or null to ignore taps. Type: ((StaffPlace) -> Unit)? */
    var onPlaceTapped: ((StaffPlace) -> Unit)? = null

    /** While writing there is no playhead: the song stays put and scrolls only to keep the selected note in sight. */
    private val isWriting get() = onPlaceTapped != null
    private val writingScroll = WritingScroll()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var touchedX = 0f
    private var touchedY = 0f
    private var isDragging = false
    private val staffPainter = StaffPainter(context)

    /**
     * Lets the player slide the lesson by hand to study it, and is told which note is at the line; null while it
     * is played or heard, which puts it back where the state says. Type: ((Int) -> Unit)?
     */
    var onStudied: ((Int) -> Unit)? = null
        set(value) {
            field = value
            studiedSlot = null
            flick.forceFinished(true)
            invalidate()
        }

    /** Slot the player slid to the line, or null if they haven't. */
    private var studiedSlot: Double? = null
    private val flick = OverScroller(context)
    private var velocityTracker: VelocityTracker? = null

    /** While writing, the slot of the selected rest, or null for none. Type: Int? */
    var selectedRestSlot: Int? = null
        set(value) {
            if (field != value) mustShowSelected = true
            field = value
            invalidate()
        }
    private val writingPaint = strokePaint(androidx.appcompat.R.attr.colorPrimary, WRITING_STROKE_DP).apply {
        pathEffect = DashPathEffect(floatArrayOf(WRITING_DASH_DP * density, WRITING_DASH_DP * density), 0f)
    }
    private val selectedRestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@TabStaffView, com.google.android.material.R.attr.colorPrimaryContainer)
    }
    private var staffScore: StaffScore? = null
    private val signPainter = SignPainter(
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, SIGN_TEXT_SIZE_SP, resources.displayMetrics),
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface)
    )

    /** Where the piece keeps the index finger, to write fingers under a tab of it or of a bit of it; null for none. Set before the lesson. Type: Int? */
    var indexFret: Int? = null
    private var fingers: List<Int?> = emptyList()

    /** Whether fingers are written under the lesson now. Type: Boolean */
    val hasFingers: Boolean get() = !showsStaff && fingers.any { it != null }
    private var repeatSigns: List<RepeatSign> = emptyList()

    /** Shrinks notes that would otherwise touch. */
    private var noteScale = 1f

    private var exercise: Exercise? = null
    private var lessonTimeline: LessonTimeline? = null
    internal var displayState: PracticeDisplayState? = null
        private set
    private var tabStaffLayout: TabStaffLayout? = null

    /** When set, supplies the live scroll position each frame instead of the last state. Type: (() -> Double)? */
    var playheadPositionProvider: (() -> Double)? = null
        set(value) {
            // Notes are only as far apart as they last while time runs
            if ((field == null) != (value == null)) tabStaffLayout = null
            field = value
            invalidate()
        }

    /**
     * @param exerciseToShow Exercise whose notes are drawn. Type: Exercise
     * @param latestDisplayState Latest statuses and scroll position. Type: PracticeDisplayState
     * @return Unit
     */
    fun render(exerciseToShow: Exercise, latestDisplayState: PracticeDisplayState) {
        if (exercise?.tuning != exerciseToShow.tuning || (showsWholeLesson && exercise != exerciseToShow)) tabStaffLayout = null
        if (exercise != exerciseToShow) {
            lessonTimeline = LessonTimeline(exerciseToShow)
            staffScore = StaffScore(exerciseToShow)
            repeatSigns = RepeatSign.allIn(exerciseToShow)
            fingers = indexFret?.let { FingerNumbers.of(exerciseToShow.notes, it) }.orEmpty()
            prepareSigns(exerciseToShow)
            if (showsStaff) tabStaffLayout = null
        }
        if (exercise != exerciseToShow || displayState?.playheadPosition != latestDisplayState.playheadPosition) mustShowSelected = true
        exercise = exerciseToShow
        displayState = latestDisplayState
        invalidate()
    }

    /**
     * @param lesson Lesson whose signs are painted. Type: Exercise
     * @return Unit
     */
    private fun prepareSigns(lesson: Exercise) {
        val (aboveBefore, belowBefore) = signPainter.above to signPainter.below
        signPainter.prepare(lesson, if (showsStaff) emptyList() else fingers)
        if (aboveBefore == signPainter.above && belowBefore == signPainter.below) return
        tabStaffLayout = null
        requestLayout()
    }

    /**
     * Grows by what is written above and below the notes, so that they keep their size.
     *
     * @param widthMeasureSpec Room there is. Type: Int
     * @param heightMeasureSpec Room there is. Type: Int
     * @return Unit
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(measuredWidth, measuredHeight + (signPainter.above + signPainter.below).toInt())
    }

    /**
     * Drops the cached geometry so it is rebuilt for the new size.
     *
     * @param newWidth New view width, in px. Type: Int
     * @param newHeight New view height, in px. Type: Int
     * @param oldWidth Previous view width, in px. Type: Int
     * @param oldHeight Previous view height, in px. Type: Int
     * @return Unit
     */
    override fun onSizeChanged(newWidth: Int, newHeight: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(newWidth, newHeight, oldWidth, oldHeight)
        mustShowSelected = true
        tabStaffLayout = null
    }

    /**
     * Builds the staff geometry for the current size and string count; kept
     * out of onDraw so drawing a frame allocates nothing.
     *
     * @param stringCount Strings in the tuning being shown. Type: Int
     * @param timeline Notes and rests of the lesson. Type: LessonTimeline
     * @return Geometry for the current view size. Type: TabStaffLayout
     */
    private fun buildTabStaffLayout(stringCount: Int, timeline: LessonTimeline): TabStaffLayout {
        val slotCount = timeline.events.size
        val usualSpacingPx = (if (isWriting) WRITING_SPACING_DP else NOTE_SPACING_DP) * density
        val staffSpacingPx = if (showsStaff) staffScore?.let(staffPainter::slotWidth) ?: 0f else 0f
        val widestSpacingPx = maxOf(usualSpacingPx, staffSpacingPx)
        val score = staffScore.takeIf { showsStaff }
        val roomBeforeSlotPx = if (score == null) emptyMap() else (0 until slotCount).associateWith { staffPainter.keyChangeWidth(score, it) }.filterValues { it > 0f }
        val noteSpacingPx = when {
            showsWholeLesson -> minOf(widestSpacingPx, (width - namesWidth - roomBeforeSlotPx.values.sum()) / slotCount)
            !goesByInTime -> widestSpacingPx
            else -> (0 until slotCount).maxOf { neededWidth(timeline, it) }
        }
        val beats = if (goesByInTime) timeline.events.map { it.beats } else emptyList()
        val neededBetween = { slot: Int -> (neededWidth(timeline, slot) + neededWidth(timeline, minOf(slot + 1, slotCount - 1))) / 2 }
        noteScale = minOf(1f, noteSpacingPx / (2 * NOTE_RADIUS_DP * density))
        val stringSpacingPx = (height - signPainter.above - signPainter.below - 2 * VERTICAL_PADDING_DP * density) / (stringCount - 1).coerceAtLeast(1)
        // The clef is wider than the string names, and must not cover the note to play
        playheadX = if (showsWholeLesson || isWriting) namesWidth + maxOf(noteSpacingPx / 2, if (score != null && isWriting) staffPainter.roomForAccidental else 0f) else maxOf(width * PLAYHEAD_FRACTION_OF_WIDTH, namesWidth + noteSpacingPx * ROOM_BEFORE_PLAYHEAD)
        return TabStaffLayout(
            noteSpacingPx = noteSpacingPx,
            playheadXPx = playheadX,
            topPaddingPx = signPainter.above + VERTICAL_PADDING_DP * density,
            stringSpacingPx = stringSpacingPx,
            roomBeforeSlotPx = roomBeforeSlotPx,
            slotWidthsPx = TabStaffLayout.slotWidthsInTime(beats, usualSpacingPx, neededBetween),
            beforeStartPx = if (goesByInTime) TabStaffLayout.beatWidth(beats, usualSpacingPx, neededBetween) else noteSpacingPx
        )
    }

    /**
     * @param timeline Notes and rests of the lesson. Type: LessonTimeline
     * @param slot One of them. Type: Int
     * @return Room it takes on a tab or staff that goes by, in px; long ones get more. Type: Float
     */
    private fun neededWidth(timeline: LessonTimeline, slot: Int): Float {
        val score = staffScore?.takeIf { showsStaff }
        val narrowest = score?.let { staffPainter.slotWidth(it.pieces[slot].size) } ?: (NARROWEST_SPACING_DP * density)
        val noteIndex = (timeline.events[slot] as? LessonTimeline.NoteEvent)?.noteIndex ?: return narrowest
        val lesson = exercise ?: return narrowest
        val notation = lesson.notes[noteIndex].notation
        val hasMore = lesson.arrivalAt(noteIndex) != null || (noteIndex + 1 < lesson.noteCount && lesson.arrivalAt(noteIndex + 1) != null) ||
            notation.lyric != null || notation.chordName != null
        val signs = if (score != null && score.shownHeads[noteIndex].any { it.accidental != null }) 2 * staffPainter.roomForAccidental else 0f
        return maxOf(narrowest, signs, if (hasMore) WRITING_SPACING_DP * density else 0f)
    }

    /**
     * @param slot A note or rest. Type: Int
     * @return Width of what is drawn there, in px, which a bar's line comes before. Type: Float
     */
    private fun widthDrawnAt(slot: Int): Float {
        val timeline = lessonTimeline
        return if (goesByInTime && timeline != null && slot in timeline.events.indices) neededWidth(timeline, slot) else slotWidth()
    }

    /**
     * @param canvas Canvas to draw the staff on. Type: Canvas
     * @return Unit
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val shownExercise = exercise ?: return
        val shownState = displayState ?: return
        val timeline = lessonTimeline ?: return
        val stringCount = shownExercise.tuning.strings.size
        val tabStaffLayout = tabStaffLayout ?: run {
            staffScore?.let { staffPainter.fit(it, height - signPainter.above - signPainter.below, LARGEST_HALF_SPACE_DP * density, top = signPainter.above) }
            namesWidth = if (showsStaff) staffPainter.headerWidth(requireNotNull(staffScore))
            else shownExercise.tuning.strings.maxOf { string -> stringNamePainter.widthOf(string.name, stringNamePaint) } + 2 * STRING_NAME_PADDING_DP * density
            buildTabStaffLayout(stringCount, timeline).also { tabStaffLayout = it }
        }
        if (isWriting && mustShowSelected) {
            val selectedSlot = selectedRestSlot ?: timeline.slotAtNotePosition(shownState.playheadPosition).toInt()
            writingScroll.keepInSight(selectedSlot, columnsShown())
            mustShowSelected = false
        }
        val playheadPosition = playheadPositionProvider?.invoke() ?: shownState.playheadPosition
        if (showsStaff) {
            drawStaff(canvas, requireNotNull(staffScore), timeline, tabStaffLayout, shownState, playheadPosition)
            if (playheadPositionProvider != null) postInvalidateOnAnimation()
            return
        }

        val noteNow = if (isWriting) null else shownState.noteStatuses.indexOf(TabNoteStatus.CURRENT)
            // Nothing is plucked to reach a note by sliding
            .takeIf { it >= 0 && shownExercise.arrivalAt(it) == null }?.let(shownExercise.notes::get)
        for (stringIndex in 0 until stringCount) {
            val stringLineY = tabStaffLayout.stringLineYPx(stringIndex, stringCount)
            canvas.drawLine(namesWidth, stringLineY, width.toFloat(), stringLineY, stringLinePaint)
            stringNamePainter.draw(
                canvas, shownExercise.tuning.strings[stringIndex].name, namesWidth / 2, stringLineY, stringNamePaint, noteNow?.usesString(stringIndex)
            )
        }
        // Read here because inside withClip, width and height would be the canvas's own.
        val staffWidth = width.toFloat()
        val staffHeight = height.toFloat()
        canvas.withClip(namesWidth, 0f, staffWidth, staffHeight) {
            if (hasPlayhead) canvas.drawLine(playheadX, 0f, playheadX, staffHeight, playheadPaint)

            val playheadSlot = slotAtPlayhead(timeline, playheadPosition)
            val staffMiddleY = (tabStaffLayout.stringLineYPx(0, stringCount) + tabStaffLayout.stringLineYPx(stringCount - 1, stringCount)) / 2
            val stringSpacing = abs(tabStaffLayout.stringLineYPx(0, stringCount) - tabStaffLayout.stringLineYPx(1, stringCount))
            drawWritingMarks(canvas, timeline, tabStaffLayout, playheadSlot)
            for (rest in timeline.rests) {
                if (!tabStaffLayout.isSlotVisible(rest.slot.toDouble(), playheadSlot, staffWidth)) continue
                drawRest(canvas, tabStaffLayout.slotCenterXPx(rest.slot.toDouble(), playheadSlot), staffMiddleY, stringSpacing, rest.spelling)
            }
            if (isWriting) drawBarLines(canvas, tabStaffLayout, playheadSlot, stringCount)
            val (topLineY, lowestLineY) = tabStaffLayout.stringLineYPx(stringCount - 1, stringCount) to tabStaffLayout.stringLineYPx(0, stringCount)
            drawSigns(canvas, timeline, tabStaffLayout, playheadSlot, topLineY, lowestLineY, ::barLineX)
            for (noteIndex in 0 until shownExercise.noteCount) {
                val noteSlot = timeline.slotOfNote(noteIndex)
                drawArrival(canvas, shownExercise, noteIndex, tabStaffLayout.slotCenterXPx(noteSlot - 1, playheadSlot), tabStaffLayout.slotCenterXPx(noteSlot, playheadSlot), tabStaffLayout, shownState.noteStatuses)
                if (!tabStaffLayout.isSlotVisible(noteSlot, playheadSlot, staffWidth)) continue
                val tabNote = shownExercise.notes[noteIndex]
                for (tone in tabNote.allTones) drawNote(
                    canvas = canvas,
                    centerX = tabStaffLayout.slotCenterXPx(noteSlot, playheadSlot),
                    centerY = tabStaffLayout.stringLineYPx(tone.stringIndex, stringCount),
                    label = if (tabNote.isDead) NoteMark.DEAD.symbol else tone.fret.toString(),
                    tabNoteStatus = shownState.noteStatuses[noteIndex]
                )
            }
        }
        if (playheadPositionProvider != null) postInvalidateOnAnimation()
    }

    /**
     * Marks a note reached from the one before without a pluck.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param lesson The lesson. Type: Exercise
     * @param noteIndex The note reached. Type: Int
     * @param beforeX Middle of the slot before, in px. Type: Float
     * @param centerX Middle of its slot, in px. Type: Float
     * @param layout Where each string is. Type: TabStaffLayout
     * @param statuses Status of each note, which decides its size. Type: List<TabNoteStatus>
     * @return Unit
     */
    private fun drawArrival(canvas: Canvas, lesson: Exercise, noteIndex: Int, beforeX: Float, centerX: Float, layout: TabStaffLayout, statuses: List<TabNoteStatus>) {
        val arrival = lesson.arrivalAt(noteIndex) ?: return
        if (centerX < 0 || beforeX > width) return
        val radius = radiusOf(TabNoteStatus.UPCOMING)
        val from = lesson.notes[noteIndex - 1].allTones
        val to = lesson.notes[noteIndex].allTones
        val color = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface)
        val unit = ARRIVAL_UNIT_DP * density
        from.zip(to).forEachIndexed { index, (before, here) ->
            val y = layout.stringLineYPx(here.stringIndex, lesson.tuning.strings.size)
            val isUp = here.fret > before.fret
            val isSlide = arrival == Arrival.SLIDE
            val fromBeside = if (isSlide) radiusOf(statuses[noteIndex - 1]) + unit / 2 else radius * 0.7f
            val toBeside = if (isSlide) radiusOf(statuses[noteIndex]) + unit / 2 else radius * 0.7f
            // It leans the way the pitch goes
            val lean = if (isSlide) unit * (if (isUp) -1 else 1) else 0f
            val lift = if (isSlide) 0f else radius * 0.7f
            val span = ArrivalPainter.Span(beforeX + fromBeside, y - lean - lift, centerX - toBeside, y + lean - lift)
            // Below a slide, because the bar's number is above it
            arrivalPainter.draw(canvas, arrival, isUp, span, unit, color, PointF((beforeX + centerX) / 2, if (isSlide) y + 3 * unit else y - unit / 2).takeIf { index == from.lastIndex })
        }
    }

    /**
     * While writing, shows where each bar begins and which one it is.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param layout Where slots and strings are. Type: TabStaffLayout
     * @param playheadSlot Slot at the playhead. Type: Double
     * @param stringCount Strings of the bass. Type: Int
     * @return Unit
     */
    private fun drawBarLines(canvas: Canvas, layout: TabStaffLayout, playheadSlot: Double, stringCount: Int) {
        val top = layout.stringLineYPx(stringCount - 1, stringCount)
        val bottom = layout.stringLineYPx(0, stringCount)
        staffScore?.pieces?.forEachIndexed { slot, pieces ->
            // A long note can go on into several bars, which begin while it sounds
            pieces.withIndex().filter { it.value.startsBar }.forEach { (index, piece) ->
                val x = barLineX(layout.slotCenterXPx(slot.toDouble(), playheadSlot), slotWidth(), pieces.size, index)
                canvas.drawLine(x, minOf(top, bottom), x, maxOf(top, bottom), stringLinePaint)
                canvas.drawText(piece.barNumber.toString(), x, minOf(top, bottom) - BAR_NUMBER_GAP_DP * density, barNumberPaint)
            }
        }
    }

    /**
     * @param centerX Middle of a slot, in px. Type: Float
     * @param slotWidth Width of a slot, in px. Type: Float
     * @param pieceCount Symbols in it, which a tab doesn't draw. Type: Int
     * @param pieceIndex Symbol a bar begins with. Type: Int
     * @return Where that bar's line is on the tab, in px. Type: Float
     */
    @Suppress("UNUSED_PARAMETER") // As a staff places them
    private fun barLineX(centerX: Float, slotWidth: Float, pieceCount: Int, pieceIndex: Int): Float =
        centerX + if (pieceIndex == 0) -slotWidth / 2 else slotWidth * BAR_IN_NOTE_SHIFT

    /**
     * Draws what is written around the notes, on a tab or a staff.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param timeline Slot of each note. Type: LessonTimeline
     * @param layout Where each slot is. Type: TabStaffLayout
     * @param playheadSlot Slot at the playhead. Type: Double
     * @param topLineY Highest line, in px. Type: Float
     * @param lowestLineY Lowest line, in px. Type: Float
     * @param barLineX Where a bar's line is, from its slot's middle and width and which of its symbols it comes before. Type: (Float, Float, Int, Int) -> Float
     * @return Unit
     */
    private fun drawSigns(
        canvas: Canvas, timeline: LessonTimeline, layout: TabStaffLayout, playheadSlot: Double, topLineY: Float, lowestLineY: Float,
        barLineX: (Float, Float, Int, Int) -> Float
    ) {
        val pieces = staffScore?.pieces ?: return
        val edge = SIGN_EDGE_DP * density
        for (sign in repeatSigns) {
            val x = barLineX(layout.slotCenterXPx(sign.slot.toDouble(), playheadSlot), widthDrawnAt(sign.slot), pieces.getOrNull(sign.slot)?.size ?: 1, sign.pieceIndex) -
                if (sign.pieceIndex == 0) layout.roomBefore(sign.slot) else 0f
            signPainter.drawRepeat(canvas, sign, x, topLineY, lowestLineY, REPEAT_UNIT_DP * density)
        }
        val wordsWidth = maxOf(slotWidth(), NOTE_SPACING_DP * density) * SLOTS_OF_WORDS
        for (noteIndex in 0 until (exercise?.noteCount ?: 0)) {
            val x = layout.slotCenterXPx(timeline.slotOfNote(noteIndex), playheadSlot)
            // Words can be longer than their slot
            if (x < -wordsWidth || x > width + slotWidth()) continue
            signPainter.drawSigns(
                canvas, noteIndex, { layout.slotCenterXPx(timeline.slotOfNote(it), playheadSlot) }, right = x + wordsWidth, top = edge, bottom = height - edge
            )
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param score The lesson as written music. Type: StaffScore
     * @param timeline Slot of each note and rest. Type: LessonTimeline
     * @param layout Where each slot is. Type: TabStaffLayout
     * @param state Status of each note. Type: PracticeDisplayState
     * @param playheadPosition Where the lesson is, in note positions. Type: Double
     * @return Unit
     */
    private fun drawStaff(
        canvas: Canvas, score: StaffScore, timeline: LessonTimeline, layout: TabStaffLayout, state: PracticeDisplayState, playheadPosition: Double
    ) {
        val staffWidth = width.toFloat()
        val staffHeight = height.toFloat()
        val playheadSlot = slotAtPlayhead(timeline, playheadPosition)
        val slotWidth = layout.noteSpacingPx
        // The clef stays while the notes go by, so it shows the key of those beside it
        val firstSlotShown = timeline.events.indices.lastOrNull { barLeftOf(layout, it, playheadSlot) < namesWidth } ?: 0
        staffPainter.drawStaff(canvas, score, staffWidth, key = score.keyAtSlot(firstSlotShown))
        canvas.withClip(namesWidth, 0f, staffWidth, staffHeight) {
            if (hasPlayhead) canvas.drawLine(playheadX, 0f, playheadX, staffHeight, playheadPaint)
            drawWritingMarks(canvas, timeline, layout, playheadSlot)
            for (event in timeline.events) {
                if (!layout.isSlotVisible(event.slot.toDouble(), playheadSlot, staffWidth)) continue
                val centerX = layout.slotCenterXPx(event.slot.toDouble(), playheadSlot)
                val pieces = score.pieces[event.slot]
                if (pieces.first().startsBar) staffPainter.drawBarLine(canvas, barLeftOf(layout, event.slot, playheadSlot), pieces.first().barNumber)
                // Once the clef shows the new key, half a sign beside it would only confuse whoever writes
                val left = barLeftOf(layout, event.slot, playheadSlot)
                if (!isWriting || left >= namesWidth) staffPainter.drawKeyChange(canvas, score, event.slot, left)
                when (event) {
                    is LessonTimeline.NoteEvent -> staffPainter.drawNote(
                        canvas, centerX, widthDrawnAt(event.slot), score.shownHeads[event.noteIndex], pieces, score.hasRhythm, state.noteStatuses[event.noteIndex],
                        isDead = exercise?.notes?.get(event.noteIndex)?.isDead == true
                    )
                    is LessonTimeline.RestEvent -> staffPainter.drawRest(canvas, centerX, slotWidth, pieces)
                }
            }
            for (noteIndex in state.noteStatuses.indices) {
                val slot = timeline.slotOfNote(noteIndex)
                val centerX = layout.slotCenterXPx(slot, playheadSlot)
                if (centerX < 0 || layout.slotCenterXPx(slot - 1, playheadSlot) > staffWidth) continue
                exercise?.arrivalAt(noteIndex)?.let { staffPainter.drawSlotArrival(canvas, score, noteIndex, layout.slotCenterXPx(slot - 1, playheadSlot), centerX, slotWidth, it) }
            }
            drawSigns(canvas, timeline, layout, playheadSlot, staffPainter.topLineY, staffPainter.lowestLineY, staffPainter::barLineX)
        }
    }

    /**
     * @param layout Where slots are. Type: TabStaffLayout
     * @param slot A note or rest. Type: Int
     * @param playheadSlot Slot at the playhead. Type: Double
     * @return Where its room begins, with that of a new key before it, in px. Type: Float
     */
    private fun barLeftOf(layout: TabStaffLayout, slot: Int, playheadSlot: Double): Float =
        layout.slotCenterXPx(slot.toDouble(), playheadSlot) - widthDrawnAt(slot) / 2 - layout.roomBefore(slot)

    /**
     * While writing, marks the selected rest and the empty place where the next note goes.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param timeline Where notes and rests are. Type: LessonTimeline
     * @param layout Where slots are. Type: TabStaffLayout
     * @param playheadSlot Slot at the playhead. Type: Double
     * @return Unit
     */
    private fun drawWritingMarks(canvas: Canvas, timeline: LessonTimeline, layout: TabStaffLayout, playheadSlot: Double) {
        if (!isWriting) return
        val halfWidth = WRITING_MARK_HALF_WIDTH_DP * density
        val margin = VERTICAL_PADDING_DP * density / 2
        val radius = WRITING_MARK_RADIUS_DP * density

        fun markAt(slot: Int, paint: Paint) {
            val x = layout.slotCenterXPx(slot.toDouble(), playheadSlot)
            canvas.drawRoundRect(x - halfWidth, margin, x + halfWidth, height - margin, radius, radius, paint)
        }
        selectedRestSlot?.let { markAt(it, selectedRestPaint) }
        markAt(timeline.events.size, writingPaint)
        val x = layout.slotCenterXPx(timeline.events.size.toDouble(), playheadSlot)
        val arm = WRITING_PLUS_DP * density
        canvas.drawLine(x - arm, height / 2f, x + arm, height / 2f, playheadPaint)
        canvas.drawLine(x, height / 2f - arm, x, height / 2f + arm, playheadPaint)
    }

    /**
     * @param event A touch. Type: MotionEvent
     * @return True if the view takes it. Type: Boolean
     */
    @SuppressLint("ClickableViewAccessibility") // What a tap does here has buttons of its own
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val onTapped = onPlaceTapped ?: return if (onStudied != null) onStudyTouch(event) else super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchedX = event.x
                isDragging = false
            }
            MotionEvent.ACTION_MOVE -> dragTo(event.x)
            MotionEvent.ACTION_UP -> if (!isDragging) placeAt(event.x, event.y)?.let(onTapped)
        }
        return true
    }

    /**
     * @param event A touch while the lesson can be studied. Type: MotionEvent
     * @return True, as the view takes it. Type: Boolean
     */
    private fun onStudyTouch(event: MotionEvent): Boolean {
        val tracker = velocityTracker ?: VelocityTracker.obtain().also { velocityTracker = it }
        tracker.addMovement(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                flick.forceFinished(true)
                tracker.clear()
                tracker.addMovement(event)
                touchedX = event.x
                touchedY = event.y
                isDragging = false
            }
            // A finger moving mostly up or down is scrolling the page
            MotionEvent.ACTION_MOVE -> if (isDragging || abs(event.x - touchedX) > abs(event.y - touchedY)) dragTo(event.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracker.computeCurrentVelocity(MILLIS_PER_SECOND)
                if (isDragging && event.actionMasked == MotionEvent.ACTION_UP) flickOn(-tracker.xVelocity)
                tracker.recycle()
                velocityTracker = null
            }
        }
        return true
    }

    /**
     * Goes on a little after a quick slide, as lists do.
     *
     * @param pxPerSecond Speed towards the end of the lesson. Type: Float
     * @return Unit
     */
    private fun flickOn(pxPerSecond: Float) {
        if (abs(pxPerSecond) < ViewConfiguration.get(context).scaledMinimumFlingVelocity) return
        val furthest = ((lessonTimeline ?: return).events.lastIndex * slotWidth()).toInt()
        flick.fling((slotNow() * slotWidth()).toInt(), 0, pxPerSecond.toInt(), 0, 0, furthest, 0, 0)
        postInvalidateOnAnimation()
    }

    /** Moves a flicked lesson on by one frame. */
    override fun computeScroll() {
        if (onStudied == null || !flick.computeScrollOffset()) return
        study((flick.currX / slotWidth()).toDouble())
        postInvalidateOnAnimation()
    }

    /** @return Slot at the line, whether the player slid there or not. Type: Double */
    private fun slotNow(): Double = studiedSlot ?: (lessonTimeline?.slotAtNotePosition(displayState?.playheadPosition ?: 0.0) ?: 0.0)

    /**
     * @param slot Slot to put at the line; kept inside the lesson. Type: Double
     * @return Unit
     */
    private fun study(slot: Double) {
        val timeline = lessonTimeline ?: return
        val onStudied = onStudied ?: return
        val inside = slot.coerceIn(timeline.slotOfNote(0), timeline.slotOfNote(timeline.lastNoteIndex))
        val noteBefore = timeline.noteNearest(slotNow())
        studiedSlot = inside
        val note = timeline.noteNearest(inside)
        if (note != noteBefore) onStudied(note)
        invalidate()
    }

    /**
     * Lets a screen reader go through the lesson too.
     *
     * @param info Told what can be done. Type: AccessibilityNodeInfo
     * @return Unit
     */
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (onStudied == null) return
        info.isScrollable = true
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    /**
     * @param action What a screen reader asks for. Type: Int
     * @param arguments Its details. Type: Bundle?
     * @return Whether it was done. Type: Boolean
     */
    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val step = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1
            else -> 0
        }
        val timeline = lessonTimeline
        if (step == 0 || onStudied == null || timeline == null) return super.performAccessibilityAction(action, arguments)
        val target = timeline.noteNearest(slotNow()) + step
        if (target !in 0..timeline.lastNoteIndex) return false
        study(timeline.slotOfNote(target))
        return true
    }

    /**
     * @param x Where the finger is now, in px. Type: Float
     * @return Unit
     */
    private fun dragTo(x: Float) {
        if (!isDragging && abs(x - touchedX) < touchSlop) return
        isDragging = true
        parent?.requestDisallowInterceptTouchEvent(true)
        val slots = ((touchedX - x) / slotWidth()).toDouble()
        touchedX = x
        if (!isWriting) return study(slotNow() + slots)
        val slotCount = (lessonTimeline ?: return).events.size + 1
        writingScroll.dragBy(slots, columnsShown(), slotCount)
        invalidate()
    }

    /** True if the lesson moves past a line that shows what to play now. Type: Boolean */
    private val hasPlayhead get() = !showsWholeLesson && !isWriting

    /** True if it moves with the click. A tab that waits keeps the next note in sight instead, however long this one lasts. Type: Boolean */
    private val goesByInTime get() = hasPlayhead && playheadPositionProvider != null

    /**
     * @param timeline Slot of each note and rest. Type: LessonTimeline
     * @param playheadPosition Where the lesson is, in note positions. Type: Double
     * @return The slot drawn at [playheadX]. Type: Double
     */
    private fun slotAtPlayhead(timeline: LessonTimeline, playheadPosition: Double): Double = when {
        showsWholeLesson -> 0.0
        isWriting -> writingScroll.firstSlot
        else -> studiedSlot ?: timeline.slotAtNotePosition(playheadPosition)
    }

    /** @return Distance between two slots, in px; 1 before anything is drawn. Type: Float */
    private fun slotWidth(): Float = tabStaffLayout?.noteSpacingPx ?: 1f

    /** @return Slots that fit beside the names or the clef, even with the signs of a new key among them. Type: Double */
    private fun columnsShown(): Double = ((width - playheadX - (tabStaffLayout?.mostRoomPx ?: 0f)) / slotWidth()).toDouble() + HALF_A_SLOT

    /**
     * @param slot Slot of a note or rest while writing. Type: Int
     * @return Its center from the left, in px, as last drawn. Type: Float
     */
    @VisibleForTesting
    internal fun xOfSlot(slot: Int): Float = requireNotNull(tabStaffLayout).slotCenterXPx(slot.toDouble(), writingScroll.firstSlot)

    /** @return Distance between two slots, in px, as last drawn. Type: Float */
    @VisibleForTesting
    internal fun widthOfASlot(): Float = slotWidth()

    /** @return Where the names or the clef end and the notes begin, in px. Type: Float */
    @VisibleForTesting
    internal fun firstNoteX(): Float = namesWidth

    /**
     * @param x Distance from the left, in px. Type: Float
     * @param y Distance from the top, in px. Type: Float
     * @return What is there, or null before anything is drawn. Type: StaffPlace?
     */
    private fun placeAt(x: Float, y: Float): StaffPlace? {
        val layout = tabStaffLayout ?: return null
        val timeline = lessonTimeline ?: return null
        val stringCount = exercise?.tuning?.strings?.size ?: return null
        val slot = layout.slotAtXPx(x, writingScroll.firstSlot)
        if (slot < 0) return null
        val event = timeline.events.getOrNull(slot)
        val noteIndex = (event as? LessonTimeline.NoteEvent)?.noteIndex
        val place = if (showsStaff) StaffPlace(noteIndex, step = staffPainter.stepAt(y))
        else StaffPlace(noteIndex, stringIndex = (0 until stringCount).minBy { abs(layout.stringLineYPx(it, stringCount) - y) })
        return if (event is LessonTimeline.RestEvent) place.copy(restBefore = event.before, restPart = event.part) else place
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param centerX Horizontal center of the note. Type: Float
     * @param centerY Vertical center of the note (its string line). Type: Float
     * @param label Its fret, or a cross. Type: String
     * @param tabNoteStatus Decides the note's color. Type: TabNoteStatus
     * @return Unit
     */
    private fun drawNote(canvas: Canvas, centerX: Float, centerY: Float, label: String, tabNoteStatus: TabNoteStatus) {
        noteBackgroundPaint.color = MaterialColors.getColor(this, backgroundColorAttributeFor(tabNoteStatus))
        val radius = radiusOf(tabNoteStatus)
        canvas.drawCircle(centerX, centerY, radius, noteBackgroundPaint)
        fretNumberPaint.color = MaterialColors.getColor(this, textColorAttributeFor(tabNoteStatus))
        val baselineY = centerY - (fretNumberPaint.descent() + fretNumberPaint.ascent()) / 2
        canvas.drawText(label, centerX, baselineY, fretNumberPaint)
    }

    /**
     * @param status Status of a note. Type: TabNoteStatus
     * @return Radius of its circle, in px. Type: Float
     */
    private fun radiusOf(status: TabNoteStatus): Float = (if (status == TabNoteStatus.CURRENT) CURRENT_NOTE_RADIUS_DP else NOTE_RADIUS_DP) * density * noteScale

    /**
     * Draws a rest as its standard symbols side by side, centred on the staff.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param centerX Horizontal center of the rest's slot. Type: Float
     * @param middleY Vertical middle of the staff. Type: Float
     * @param unit Distance between string lines, which sizes the symbols. Type: Float
     * @param spelling Rest values to draw, longest first. Type: List<NoteValue>
     * @return Unit
     */
    private fun drawRest(canvas: Canvas, centerX: Float, middleY: Float, unit: Float, spelling: List<NoteValue>) {
        val symbolWidth = unit * REST_SYMBOL_WIDTH_UNITS
        var symbolCenterX = centerX - symbolWidth * (spelling.size - 1) / 2
        for (value in spelling) {
            restPainter.draw(canvas, symbolCenterX, middleY, unit, value)
            symbolCenterX += symbolWidth
        }
    }

    /**
     * @param tabNoteStatus Status of a note. Type: TabNoteStatus
     * @return Theme colour role for that note's background. Type: Int
     */
    private fun backgroundColorAttributeFor(tabNoteStatus: TabNoteStatus): Int = when (tabNoteStatus) {
        TabNoteStatus.HIT -> com.google.android.material.R.attr.colorSecondary
        TabNoteStatus.MISSED -> androidx.appcompat.R.attr.colorError
        TabNoteStatus.CURRENT -> androidx.appcompat.R.attr.colorPrimary
        TabNoteStatus.UPCOMING -> com.google.android.material.R.attr.colorSurfaceContainerHighest
    }

    /**
     * @param tabNoteStatus Status of a note. Type: TabNoteStatus
     * @return Theme colour role for that note's fret number, contrasting with its background. Type: Int
     */
    private fun textColorAttributeFor(tabNoteStatus: TabNoteStatus): Int = when (tabNoteStatus) {
        TabNoteStatus.HIT -> com.google.android.material.R.attr.colorOnSecondary
        TabNoteStatus.MISSED -> com.google.android.material.R.attr.colorOnError
        TabNoteStatus.CURRENT -> com.google.android.material.R.attr.colorOnPrimary
        TabNoteStatus.UPCOMING -> com.google.android.material.R.attr.colorOnSurface
    }

    /**
     * @param colorAttribute Theme colour role for the stroke. Type: Int
     * @param strokeWidthDp Stroke width, in dp. Type: Float
     * @return A configured stroke paint. Type: Paint
     */
    private fun strokePaint(colorAttribute: Int, strokeWidthDp: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@TabStaffView, colorAttribute)
        strokeWidth = strokeWidthDp * density
        style = Paint.Style.STROKE
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000
        /** The first note stands in the middle of its slot. */
        const val HALF_A_SLOT = 0.5
        const val NOTE_SPACING_DP = 72f

        /** Two notes side by side, the one to play now being larger. */
        const val NARROWEST_SPACING_DP = 36f
        const val SIGN_TEXT_SIZE_SP = 12f
        const val SIGN_EDGE_DP = 2f
        const val REPEAT_UNIT_DP = 3f
        const val SLOTS_OF_WORDS = 4
        const val WRITING_SPACING_DP = 56f
        const val WRITING_STROKE_DP = 1.5f
        const val WRITING_DASH_DP = 6f
        const val WRITING_MARK_HALF_WIDTH_DP = 24f
        const val WRITING_MARK_RADIUS_DP = 12f
        const val WRITING_PLUS_DP = 8f
        const val LARGEST_HALF_SPACE_DP = 9f
        const val ARRIVAL_UNIT_DP = 4f
        const val BAR_NUMBER_TEXT_SIZE_DP = 11f
        const val BAR_NUMBER_GAP_DP = 9f
        const val BAR_IN_NOTE_SHIFT = 0.36f
        const val NOTE_RADIUS_DP = 16f
        const val CURRENT_NOTE_RADIUS_DP = 20f
        const val VERTICAL_PADDING_DP = 24f
        const val STRING_LINE_WIDTH_DP = 2f
        const val PLAYHEAD_WIDTH_DP = 3f
        const val FRET_TEXT_SIZE_SP = 16f
        const val STRING_NAME_TEXT_SIZE_SP = 14f
        const val STRING_NAME_PADDING_DP = 8f
        const val PLAYHEAD_FRACTION_OF_WIDTH = 0.25f

        /** Slots between the clef and the playhead, so that a note's sign shows too. */
        const val ROOM_BEFORE_PLAYHEAD = 0.8f
        const val REST_SYMBOL_WIDTH_UNITS = 0.9f
    }
}
