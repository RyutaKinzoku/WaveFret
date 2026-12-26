package com.example.wavefret.practice.accompany

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.children
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.practice.PracticeActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

/**
 * Getting ready to play with a guitarist: write the chords of any song, or
 * pick a common progression, then practise following them or get a bass
 * line to learn. Chords nobody told you beforehand are one tap away.
 *
 * Android framework glue around the tested [ChordSymbolParser],
 * [BassLineWriter] and [GuitarProgressions]; verified on-device.
 */
class AccompanyActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)
    private val preferences by lazy { AccompanyPreferences(this) }
    private var progression = GuitarProgressions.ALL.first()
    private var majorKey = GuitarProgressions.KEYS.first { !it.isMinor }
    private var minorKey = GuitarProgressions.KEYS.first { it.isMinor }

    private lateinit var chordsLayout: TextInputLayout
    private lateinit var chordsEditText: TextInputEditText

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_accompany)
        findViewById<View>(R.id.accompanyRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.skill_accompany_title)
            setNavigationOnClickListener { finish() }
        }
        chordsLayout = findViewById(R.id.accompanyChordsLayout)
        chordsEditText = findViewById(R.id.accompanyChordsEditText)
        chordsEditText.setText(preferences.chordsText.ifEmpty { namesOf(progression.inKey(keyOf(progression))) })

        addChips(R.id.accompanyNamesChipGroup, listOf(ENGLISH_NAMES to false, LATIN_NAMES to true), preferences.usesLatinNames, ::useNames)
        showProgressions()
        showKeys()
        addChips(R.id.accompanyCapoChipGroup, CAPO_FRETS.map { (if (it == 0) getString(R.string.accompany_no_capo) else numberText(it)) to it }, 0) {}
        addChips(R.id.accompanyBarChipGroup, BAR_CHOICES.map { getString(R.string.write_beats_per_bar, it, QUARTERS) to it }, BAR_CHOICES.last()) {}
        addChips(
            R.id.accompanyStyleChipGroup,
            listOf(
                getString(R.string.bass_line_roots) to BassLineStyle.ROOTS,
                getString(R.string.bass_line_root_and_fifth) to BassLineStyle.ROOT_AND_FIFTH,
                getString(R.string.bass_line_walking) to BassLineStyle.WALKING
            ),
            BassLineStyle.ROOTS
        ) {}
        findViewById<View>(R.id.accompanyFollowButton).setOnClickListener {
            soundingChords()?.let { startActivity(FollowActivity.intentFor(this, it, chosen(R.id.accompanyBarChipGroup), tempoBpm(), isSurprise = false)) }
        }
        findViewById<View>(R.id.accompanySurpriseButton).setOnClickListener {
            startActivity(FollowActivity.intentFor(this, GuitarProgressions.surprise(), chosen(R.id.accompanyBarChipGroup), tempoBpm(), isSurprise = true))
        }
        findViewById<View>(R.id.accompanyWriteButton).setOnClickListener { writeBassLine() }
    }

    /** Keeps the chords for next time. */
    override fun onPause() {
        super.onPause()
        preferences.chordsText = chordsEditText.text?.toString().orEmpty()
    }

    /**
     * @param groupId Group to fill again. Type: Int
     * @param choices Label and value of each chip. Type: List<Pair<String, V>>
     * @param chosen Value that starts chosen, or null for none. Type: V?
     * @param onChosen Takes the value tapped. Type: (V) -> Unit
     * @return Unit
     */
    private fun <V : Any> addChips(groupId: Int, choices: List<Pair<String, V>>, chosen: V?, onChosen: (V) -> Unit) {
        val chipGroup = findViewById<ChipGroup>(groupId)
        chipGroup.removeAllViews()
        for ((label, value) in choices) {
            val chip = layoutInflater.inflate(R.layout.item_string_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.tag = value
            chip.isCheckedIconVisible = false
            chip.setOnClickListener { onChosen(value) }
            chipGroup.addView(chip)
            chip.isChecked = value == chosen
        }
    }

    /**
     * @param groupId Group whose chosen value is wanted. Type: Int
     * @return It. Type: V
     */
    @Suppress("UNCHECKED_CAST") // Each group holds one type, set in onCreate
    private fun <V> chosen(groupId: Int): V = findViewById<ChipGroup>(groupId).children.first { (it as Chip).isChecked }.tag as V

    /**
     * @param progression A progression. Type: GuitarProgressions.Progression
     * @return The key it is offered in. Type: GuitarProgressions.Key
     */
    private fun keyOf(progression: GuitarProgressions.Progression): GuitarProgressions.Key = if (progression.isMinor) minorKey else majorKey

    /** Offers the common progressions by their chords, in the keys last chosen. */
    private fun showProgressions() {
        val choices = GuitarProgressions.ALL.map {
            val key = keyOf(it)
            val isBlues = it.degrees.size > CHORDS_IN_TITLE
            (if (isBlues) getString(R.string.accompany_blues, key.chord.name(preferences.usesLatinNames)) else namesOf(it.inKey(key))) to it
        }
        val written = chordsEditText.text?.toString().orEmpty()
        addChips(R.id.accompanyProgressionChipGroup, choices, progression.takeIf { written == namesOf(it.inKey(keyOf(it))) }) {
            progression = it
            showKeys()
            writeProgression()
        }
    }

    /** Offers the keys the chosen progression goes in. */
    private fun showKeys() {
        val choices = GuitarProgressions.keysFor(progression).map { it.chord.name(preferences.usesLatinNames) to it }
        addChips(R.id.accompanyKeyChipGroup, choices, keyOf(progression)) {
            if (it.isMinor) minorKey = it else majorKey = it
            writeProgression()
            showProgressions()
        }
    }

    /** Puts the chosen progression, in the chosen key, in the chords field. */
    private fun writeProgression() {
        chordsLayout.error = null
        chordsEditText.setText(namesOf(progression.inKey(keyOf(progression))))
    }

    /**
     * @param latin True for Do, Re, Mi. Type: Boolean
     * @return Unit
     */
    private fun useNames(latin: Boolean) {
        val written = ChordSymbolParser().parse(chordsEditText.text?.toString().orEmpty())
        preferences.usesLatinNames = latin
        if (written is ChordSymbolParser.Parsed.Chords) chordsEditText.setText(namesOf(written.chords))
        showProgressions()
        showKeys()
    }

    /**
     * @param chords Chords. Type: List<ChordSymbol>
     * @return Their names, one after another. Type: String
     */
    private fun namesOf(chords: List<ChordSymbol>): String = chords.joinToString(" ") { it.name(preferences.usesLatinNames) }

    /** @return The chords as they sound with the capo, or null after saying what is wrong with them. Type: List<ChordSymbol>? */
    private fun soundingChords(): List<ChordSymbol>? {
        val parsed = ChordSymbolParser().parse(chordsEditText.text?.toString().orEmpty())
        chordsLayout.error = when (parsed) {
            is ChordSymbolParser.Parsed.Unknown -> getString(R.string.accompany_unknown_chord, parsed.word)
            ChordSymbolParser.Parsed.Empty -> getString(R.string.accompany_no_chords)
            is ChordSymbolParser.Parsed.Chords -> null
        }
        val capoFret: Int = chosen(R.id.accompanyCapoChipGroup)
        return (parsed as? ChordSymbolParser.Parsed.Chords)?.chords?.map { it.raisedBy(capoFret) }
    }

    /** @return The speed written, or a comfortable one if it can't be used. Type: Int */
    private fun tempoBpm(): Int =
        findViewById<TextView>(R.id.accompanyTempoEditText).text.toString().toIntOrNull()?.takeIf { it in TEMPO_RANGE_BPM } ?: USUAL_TEMPO_BPM

    /** Saves a bass line for the chords in the library and opens it to practise. */
    private fun writeBassLine() {
        val chords = soundingChords() ?: return
        val songName = findViewById<TextView>(R.id.accompanyTitleEditText).text.toString().trim()
        val title = songName.ifEmpty { getString(R.string.accompany_line_title, namesOf(chords.take(CHORDS_IN_TITLE))) }
        val lesson = BassLineWriter().write(title, chords, chosen(R.id.accompanyStyleChipGroup), chosen(R.id.accompanyBarChipGroup), tempoBpm())
        val saved = appContainer.importedExercisesRepository.saveBeside(lesson)
        startActivity(PracticeActivity.intentFor(this, saved.title))
    }

    /**
     * @param number A number to show. Type: Int
     * @return It in the player's language. Type: String
     */
    private fun numberText(number: Int): String = String.format(Locale.getDefault(), "%d", number)

    private companion object {
        const val QUARTERS = 4
        const val ENGLISH_NAMES = "C D E"
        const val LATIN_NAMES = "Do Re Mi"
        const val USUAL_TEMPO_BPM = 80
        const val CHORDS_IN_TITLE = 4
        val CAPO_FRETS = 0..9
        val BAR_CHOICES = listOf(3, 4)
        val TEMPO_RANGE_BPM = 40..200
    }
}
