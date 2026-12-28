package com.example.wavefret.practice.jam

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * The way from the first note to the last level, one mineral per skill:
 * which are the player's, which one is filling up and what the rest take.
 *
 * Android framework glue — the numbers come from the tested
 * [MineralProgress] — verified in rendered screens.
 */
class MineralsActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_minerals)
        findViewById<View>(R.id.mineralsRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.minerals_title)
            setNavigationOnClickListener { finish() }
        }
        show(appContainer.jamProfileRepository.load().minerals)
    }

    /**
     * @param minerals What the player has collected. Type: MineralProgress
     * @return Unit
     */
    private fun show(minerals: MineralProgress) {
        val count = minerals.collected.size
        findViewById<TextView>(R.id.mineralsCountTextView).text = resources.getQuantityString(R.plurals.minerals_count, count, count, Mineral.entries.size)
        findViewById<TextView>(R.id.mineralsNoteTextView).apply {
            isVisible = minerals.current == null || minerals.isEasedOff
            text = if (minerals.current == null) JamTexts.placeOf(resources, minerals) else getString(R.string.minerals_eased_off)
        }
        val list = findViewById<LinearLayout>(R.id.mineralsList)
        list.removeAllViews()
        Mineral.entries.forEach { mineral ->
            val row = layoutInflater.inflate(R.layout.item_mineral, list, false)
            fill(row, mineral, minerals)
            row.setOnClickListener { askToStartAt(mineral) }
            list.addView(row)
            // Open on the one being worked on, with what was just collected above it.
            if (mineral == minerals.current) row.doOnLayout { findViewById<NestedScrollView>(R.id.mineralsScrollView).scrollTo(0, list.top + row.top - row.height * ROWS_ABOVE_CURRENT) }
        }
    }

    /**
     * @param row A row of the list. Type: View
     * @param mineral What it shows. Type: Mineral
     * @param minerals What the player has collected. Type: MineralProgress
     * @return Unit
     */
    private fun fill(row: View, mineral: Mineral, minerals: MineralProgress) {
        row.findViewById<ImageView>(R.id.mineralGemImageView).setImageDrawable(MineralGem.of(this, mineral, minerals))
        row.findViewById<TextView>(R.id.mineralNameTextView).setText(JamTexts.nameOf(mineral))
        row.findViewById<TextView>(R.id.mineralSkillTextView).text = getString(R.string.minerals_level, mineral.level, getString(JamTexts.nameOf(mineral.skill)))
        row.findViewById<TextView>(R.id.mineralStateTextView).text = when {
            mineral in minerals.collected -> getString(R.string.minerals_collected)
            mineral == minerals.current || minerals.percentOf(mineral) > 0 -> getString(R.string.minerals_percent, minerals.percentOf(mineral))
            minerals.isSkipped(mineral) -> getString(R.string.minerals_not_played)
            else -> ""
        }
        if (mineral == minerals.current) row.setBackgroundColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorSurfaceContainerHigh))
    }

    /**
     * @param mineral Where the player wants the jam to go on. Type: Mineral
     * @return Unit
     */
    private fun askToStartAt(mineral: Mineral) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.minerals_start_title, getString(JamTexts.nameOf(mineral))))
            .setMessage(getString(R.string.minerals_start_message, mineral.level, getString(JamTexts.nameOf(mineral.skill))))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.minerals_start_here) { _, _ ->
                val moved = appContainer.jamProfileRepository.load().startingAt(mineral)
                appContainer.jamProfileRepository.save(moved)
                show(moved.minerals)
            }
            .show()
    }

    private companion object {
        const val ROWS_ABOVE_CURRENT = 3
    }
}
