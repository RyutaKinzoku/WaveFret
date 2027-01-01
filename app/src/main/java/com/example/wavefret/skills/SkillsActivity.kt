package com.example.wavefret.skills

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.accompany.AccompanyActivity
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.practice.chords.NameChordActivity
import com.example.wavefret.practice.neck.NeckActivity
import com.example.wavefret.practice.reading.ReadingActivity
import com.google.android.material.appbar.MaterialToolbar

/** What helps with every song: the notes on the neck, playing along with a guitarist, chords, reading and hearing. */
class SkillsActivity : WaveFretActivity() {

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_skills)
        findViewById<View>(R.id.skillsRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.home_skills_title)
            setNavigationOnClickListener { finish() }
        }
        bind(R.id.skillNeck, R.drawable.ic_neck, R.string.skill_neck_title, R.string.skill_neck_body, NeckActivity::class.java)
        bind(R.id.skillAccompany, R.drawable.ic_library_music, R.string.skill_accompany_title, R.string.skill_accompany_body, AccompanyActivity::class.java)
        bind(R.id.skillChords, R.drawable.ic_tuner, R.string.skill_chords_title, R.string.skill_chords_body, ChordsActivity::class.java)
        bind(R.id.skillNameChord, R.drawable.ic_mic, R.string.skill_name_chord_title, R.string.skill_name_chord_body, NameChordActivity::class.java)
        bind(R.id.skillReading, R.drawable.ic_music_note, R.string.skill_reading_title, R.string.skill_reading_body, ReadingActivity::class.java)
        bind(R.id.skillEarTraining, R.drawable.ic_hear, R.string.home_ear_training_title, R.string.home_ear_training_body, EarTrainingActivity::class.java)
    }

    /**
     * @param rowId Row to fill. Type: Int
     * @param icon Its icon. Type: Int
     * @param title Name of the skill. Type: Int
     * @param body What it teaches. Type: Int
     * @param screen Screen it opens. Type: Class<out Activity>
     * @return Unit
     */
    private fun bind(@IdRes rowId: Int, @DrawableRes icon: Int, @StringRes title: Int, @StringRes body: Int, screen: Class<out Activity>) {
        val row = findViewById<View>(rowId)
        row.findViewById<ImageView>(R.id.addSongOptionIcon).setImageResource(icon)
        row.findViewById<TextView>(R.id.addSongOptionTitle).setText(title)
        row.findViewById<TextView>(R.id.addSongOptionBody).text = LatinNoteNames.inText(this, getString(body))
        row.setOnClickListener { if (screen in PLAYED_AT_ONCE) startPlaying(Intent(this, screen)) else startActivity(Intent(this, screen)) }
    }

    private companion object {
        /** Screens that start listening to the bass; the others first ask for something else. */
        val PLAYED_AT_ONCE = setOf(NeckActivity::class.java, ReadingActivity::class.java, ChordsActivity::class.java, NameChordActivity::class.java)
    }
}
