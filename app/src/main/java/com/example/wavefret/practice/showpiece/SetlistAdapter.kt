package com.example.wavefret.practice.showpiece

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.ShownNames
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * Shows the rows of the "Play something" screen.
 *
 * Android framework glue; the rows come from the tested [SetlistRows].
 *
 * @property rows Rows, top to bottom. Type: List<SetlistRow>
 * @property lessonNamed Finds a riff's lesson. Type: (String) -> Exercise?
 * @property actions What the player's taps do. Type: Actions
 */
class SetlistAdapter(
    private val rows: List<SetlistRow>,
    private val lessonNamed: (String) -> Exercise?,
    private val actions: Actions
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    /** What the player can do from the list. */
    interface Actions {
        /** Opens the next step of a riff. @param title The riff. Type: String */
        fun practise(title: String)

        /** Looks for the tab of a riff. @param title The riff. Type: String */
        fun findTab(title: String)

        /** Shows what else can be done with a riff. @param anchor View tapped. Type: View. @param piece The riff. Type: Showpiece */
        fun showOptions(anchor: View, piece: Showpiece)

        /** Puts a suggested riff on the list. @param riff The riff. Type: PartyRiff */
        fun add(riff: PartyRiff)

        /** Lets the player choose one of their lessons. */
        fun addLesson()
    }

    /** @param position Row index. Type: Int. @return The layout that shows it. Type: Int */
    override fun getItemViewType(position: Int): Int = when (rows[position]) {
        is SetlistRow.Heading -> R.layout.item_song_to_learn_stage
        is SetlistRow.Suggestion -> R.layout.item_library_song_to_learn
        is SetlistRow.AddLesson -> R.layout.item_showpiece_add
        is SetlistRow.Ready, is SetlistRow.Learning, is SetlistRow.FirstRiff -> R.layout.item_showpiece
    }

    /** @return How many rows there are. Type: Int */
    override fun getItemCount(): Int = rows.size

    /**
     * @param parent List the row goes in. Type: ViewGroup
     * @param viewType The row's layout. Type: Int
     * @return A holder for the row. Type: RecyclerView.ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
        object : RecyclerView.ViewHolder(LayoutInflater.from(parent.context).inflate(viewType, parent, false)) {}

    /**
     * @param holder Row to fill. Type: RecyclerView.ViewHolder
     * @param position Row index. Type: Int
     * @return Unit
     */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val view = holder.itemView
        when (val row = rows[position]) {
            is SetlistRow.Heading -> (view as TextView).setText(
                when (row.section) {
                    SetlistSection.READY -> R.string.setlist_section_ready
                    SetlistSection.LEARNING -> R.string.setlist_section_learning
                    SetlistSection.SUGGESTIONS -> R.string.setlist_section_suggestions
                }
            )
            is SetlistRow.Ready -> bindReady(view, row.piece)
            is SetlistRow.Learning -> bindLearning(view, row)
            is SetlistRow.FirstRiff -> bindFirstRiff(view, row.riff)
            is SetlistRow.AddLesson -> view.findViewById<View>(R.id.setlistAddLessonButton).setOnClickListener { actions.addLesson() }
            is SetlistRow.Suggestion -> bindSuggestion(view, row.riff)
        }
    }

    /**
     * @param view Riff card. Type: View
     * @param piece A riff the player can play. Type: Showpiece
     * @return Unit
     */
    private fun bindReady(view: View, piece: Showpiece) {
        val resources = view.resources
        val lesson = lessonNamed(piece.title)?.let(piece::lessonFrom)
        bindCard(view, piece, detail = lesson?.let { LatinNoteNames.inText(view.context, ShowpieceTexts.startOf(resources, it)) }.orEmpty())
        view.findViewById<View>(R.id.showpieceSteps).isVisible = false
        bindButton(view, resources.getString(R.string.setlist_play_it), isPrimary = false) { actions.practise(piece.title) }
    }

    /**
     * @param view Riff card. Type: View
     * @param row A riff being learned. Type: SetlistRow.Learning
     * @return Unit
     */
    private fun bindLearning(view: View, row: SetlistRow.Learning) {
        val resources = view.resources
        val piece = row.piece
        val step = piece.attempt().step
        val stepText = resources.getString(R.string.setlist_step, step.ordinal + 1, ShowStep.entries.size, resources.getString(ShowpieceTexts.nameOf(step)))
        bindCard(view, piece, detail = if (row.hasLesson) stepText else resources.getString(R.string.setlist_needs_tab))
        view.findViewById<LinearProgressIndicator>(R.id.showpieceSteps).apply {
            isVisible = row.hasLesson
            max = ShowStep.entries.size
            progress = piece.stepsDone
        }
        if (row.hasLesson) {
            val label = if (piece.stepsDone == 0) R.string.setlist_start else R.string.setlist_continue
            bindButton(view, resources.getString(label), row.isNext) { actions.practise(piece.title) }
        } else {
            bindButton(view, resources.getString(R.string.setlist_find_tab), row.isNext) { actions.findTab(piece.title) }
        }
    }

    /**
     * @param view Riff card. Type: View
     * @param riff The riff to start with. Type: PartyRiff
     * @return Unit
     */
    private fun bindFirstRiff(view: View, riff: PartyRiff) {
        bindCard(view, Showpiece(riff.title), detail = view.resources.getString(R.string.setlist_first_riff_body))
        view.findViewById<View>(R.id.showpieceSteps).isVisible = false
        view.findViewById<View>(R.id.showpieceOptionsButton).isVisible = false
        bindButton(view, view.resources.getString(R.string.setlist_start), isPrimary = true) { actions.practise(riff.title) }
    }

    /**
     * @param view Suggestion row. Type: View
     * @param riff The riff. Type: PartyRiff
     * @return Unit
     */
    private fun bindSuggestion(view: View, riff: PartyRiff) {
        val resources = view.resources
        val effort = when (riff.effort) {
            RiffEffort.EASY -> R.string.riff_effort_easy
            RiffEffort.MEDIUM -> R.string.riff_effort_medium
            RiffEffort.HARD -> R.string.riff_effort_hard
        }
        view.findViewById<TextView>(R.id.librarySongToLearnTitle).text = ShownNames.of(resources, riff.title)
        view.findViewById<TextView>(R.id.librarySongToLearnDetails).text = listOfNotNull(
            ShownNames.of(resources, riff.artist),
            resources.getString(effort),
            if (riff.isBuiltIn) resources.getString(R.string.riff_built_in) else null,
            if (riff.impressedListeners) resources.getString(R.string.riff_impressed) else null
        ).joinToString(DETAIL_SEPARATOR)
        view.findViewById<TextView>(R.id.librarySongToLearnBadge).setText(R.string.setlist_add)
        view.setOnClickListener { actions.add(riff) }
    }

    /**
     * @param view Riff card. Type: View
     * @param piece The riff. Type: Showpiece
     * @param detail Line under its title. Type: String
     * @return Unit
     */
    private fun bindCard(view: View, piece: Showpiece, detail: String) {
        val shownTitle = ShownNames.of(view.resources, piece.title)
        view.findViewById<TextView>(R.id.showpieceTitle).text = shownTitle
        view.findViewById<TextView>(R.id.showpieceDetail).text = detail
        view.findViewById<View>(R.id.showpieceOptionsButton).apply {
            isVisible = true
            contentDescription = resources.getString(R.string.setlist_options, shownTitle)
            setOnClickListener { actions.showOptions(this, piece) }
        }
    }

    /**
     * @param view Riff card. Type: View
     * @param label Button text. Type: String
     * @param isPrimary True for the one thing to do now. Type: Boolean
     * @param onClick What it does. Type: () -> Unit
     * @return Unit
     */
    private fun bindButton(view: View, label: String, isPrimary: Boolean, onClick: () -> Unit) {
        val buttons = listOf(R.id.showpiecePrimaryButton to true, R.id.showpieceSecondaryButton to false)
        buttons.forEach { (buttonId, isPrimaryButton) ->
            view.findViewById<MaterialButton>(buttonId).apply {
                isVisible = isPrimaryButton == isPrimary
                text = label
                setOnClickListener { onClick() }
            }
        }
    }

    private companion object {
        const val DETAIL_SEPARATOR = " · "
    }
}
