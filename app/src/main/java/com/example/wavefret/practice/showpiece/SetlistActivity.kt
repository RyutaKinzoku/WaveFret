package com.example.wavefret.practice.showpiece

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.widget.PopupMenu
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.SongLibraryActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/**
 * "Play something": the riffs the player can play for people, the ones
 * they are learning in the order they chose, and riffs people recognise.
 *
 * Android framework glue around the tested [Setlist] and [SetlistRows].
 */
class SetlistActivity : WaveFretActivity(), SetlistAdapter.Actions {

    private val appContainer = AppContainer(this)
    private lateinit var listView: RecyclerView

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_setlist)
        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setTitle(R.string.setlist_title)
        topAppBar.setNavigationOnClickListener { finish() }
        topAppBar.applySystemBarPadding(applyTop = true, applyBottom = false)
        listView = findViewById(R.id.setlistRecyclerView)
        listView.layoutManager = LinearLayoutManager(this)
        listView.applySystemBarPadding(applyTop = false, applyBottom = true)
    }

    /**
     * Shows progress made in the practice screen as soon as the player is back.
     *
     * @return Unit
     */
    override fun onResume() {
        super.onResume()
        render()
    }

    /** @return Unit */
    private fun render() {
        val lessons = appContainer.allExercises().associateBy { it.title }
        listView.adapter = SetlistAdapter(SetlistRows.build(appContainer.setlistRepository.load(), lessons.keys), lessons::get, this)
    }

    /**
     * @param edit Change to make to the list. Type: (Setlist) -> Setlist
     * @return Unit
     */
    private fun change(edit: (Setlist) -> Setlist) {
        appContainer.setlistRepository.save(edit(appContainer.setlistRepository.load()))
        render()
    }

    /**
     * Opens a riff's next step; for a long song the player first picks the
     * part people know.
     *
     * @param title The riff. Type: String
     * @return Unit
     */
    override fun practise(title: String) {
        change { it.add(appContainer.newShowpiece(title)) }
        val piece = appContainer.setlistRepository.load().pieceNamed(title) ?: return
        val lesson = appContainer.allExercises().lastOrNull { it.title == title } ?: return
        if (piece.needsPart(lesson)) choosePart(piece) { openPractice(title) } else openPractice(title)
    }

    /**
     * @param title The riff. Type: String
     * @return Unit
     */
    private fun openPractice(title: String) = startPlaying(PracticeActivity.intentToShow(this, title))

    /**
     * @param piece The riff. Type: Showpiece
     * @param onChosen Called once the part is saved. Type: () -> Unit
     * @return Unit
     */
    private fun choosePart(piece: Showpiece, onChosen: () -> Unit) {
        val lesson = appContainer.allExercises().lastOrNull { it.title == piece.title } ?: return
        RiffPartDialog(this, lifecycleScope).show(lesson, piece.part) { part ->
            change { it.update(appContainer.newShowpiece(piece.title).copy(part = part)) }
            onChosen()
        }
    }

    /**
     * @param title The riff. Type: String
     * @return Unit
     */
    override fun findTab(title: String) =
        startActivity(SongLibraryActivity.intentToFind(this, title, PartyRiffs.named(title)?.searchTitle ?: title))

    /**
     * @param anchor View tapped. Type: View
     * @param piece The riff. Type: Showpiece
     * @return Unit
     */
    override fun showOptions(anchor: View, piece: Showpiece) {
        val hasLesson = appContainer.allExercises().any { it.title == piece.title }
        PopupMenu(this, anchor).apply {
            inflate(R.menu.menu_showpiece)
            menu.findItem(R.id.showpieceFirstMenuItem).isVisible = !piece.isReady
            menu.findItem(R.id.showpiecePartMenuItem).isVisible = hasLesson && !piece.isReady
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.showpieceFirstMenuItem -> change { it.moveToTop(piece.title) }
                    R.id.showpiecePartMenuItem -> choosePart(piece) { }
                    R.id.showpieceRemoveMenuItem -> remove(piece)
                }
                true
            }
            show()
        }
    }

    /**
     * Takes a riff off the list, with a way back; its lesson stays.
     *
     * @param piece The riff. Type: Showpiece
     * @return Unit
     */
    private fun remove(piece: Showpiece) {
        val before = appContainer.setlistRepository.load()
        change { it.remove(piece.title) }
        Snackbar.make(listView, getString(R.string.setlist_removed, ShownNames.of(resources, piece.title)), Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) { change { before } }
            .show()
    }

    /**
     * @param riff The riff. Type: PartyRiff
     * @return Unit
     */
    override fun add(riff: PartyRiff) {
        change { it.add(appContainer.newShowpiece(riff.title)) }
        val hasLesson = appContainer.allExercises().any { it.title == riff.title }
        Snackbar.make(listView, getString(R.string.setlist_added, ShownNames.of(resources, riff.title)), Snackbar.LENGTH_LONG)
            .setAction(if (hasLesson) R.string.setlist_start else R.string.setlist_find_tab) {
                if (hasLesson) practise(riff.title) else findTab(riff.title)
            }
            .show()
    }

    /** @return Unit */
    override fun addLesson() {
        val setlist = appContainer.setlistRepository.load()
        val titles = appContainer.allExercises().map { it.title }.distinct().filter { setlist.pieceNamed(it) == null }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.setlist_add_lesson)
            .setItems(titles.map { ShownNames.of(resources, it) }.toTypedArray()) { _, index -> change { it.add(appContainer.newShowpiece(titles[index])) } }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
