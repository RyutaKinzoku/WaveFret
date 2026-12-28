package com.example.wavefret.practice.jam

import android.content.res.Resources
import androidx.annotation.StringRes
import com.example.wavefret.R

/** The words the jam uses, by what they are about. */
object JamTexts {

    /**
     * @param skill A skill. Type: JamSkill
     * @return Its name. Type: Int
     */
    @StringRes
    fun nameOf(skill: JamSkill): Int = when (skill) {
        JamSkill.OPEN_STRINGS -> R.string.jam_skill_open_strings
        JamSkill.SILENCE -> R.string.jam_skill_silence
        JamSkill.THIRD_FRET -> R.string.jam_skill_third_fret
        JamSkill.SECOND_FRET -> R.string.jam_skill_second_fret
        JamSkill.OFF_BEAT -> R.string.jam_skill_off_beat
        JamSkill.OCTAVES -> R.string.jam_skill_octaves
        JamSkill.MOVING_SHAPES -> R.string.jam_skill_moving_shapes
        JamSkill.UP_THE_NECK -> R.string.jam_skill_up_the_neck
        JamSkill.RUNNING_EIGHTHS -> R.string.jam_skill_running_eighths
        JamSkill.WALKING -> R.string.jam_skill_walking
        JamSkill.MAJOR_SOUND -> R.string.jam_skill_major_sound
        JamSkill.BLUE_NOTE -> R.string.jam_skill_blue_note
        JamSkill.DISCO_OCTAVES -> R.string.jam_skill_disco_octaves
        JamSkill.DRIVING_CHANGES -> R.string.jam_skill_driving_changes
        JamSkill.FULL_SPEED -> R.string.jam_skill_full_speed
    }

    /**
     * @param mineral A mineral. Type: Mineral
     * @return Its name. Type: Int
     */
    @StringRes
    fun nameOf(mineral: Mineral): Int = when (mineral) {
        Mineral.SALT -> R.string.mineral_salt
        Mineral.COAL -> R.string.mineral_coal
        Mineral.IRON -> R.string.mineral_iron
        Mineral.COPPER -> R.string.mineral_copper
        Mineral.QUARTZ -> R.string.mineral_quartz
        Mineral.SILVER -> R.string.mineral_silver
        Mineral.AMETHYST -> R.string.mineral_amethyst
        Mineral.GOLD -> R.string.mineral_gold
        Mineral.GARNET -> R.string.mineral_garnet
        Mineral.AQUAMARINE -> R.string.mineral_aquamarine
        Mineral.OPAL -> R.string.mineral_opal
        Mineral.SAPPHIRE -> R.string.mineral_sapphire
        Mineral.EMERALD -> R.string.mineral_emerald
        Mineral.RUBY -> R.string.mineral_ruby
        Mineral.DIAMOND -> R.string.mineral_diamond
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param minerals What the player has collected. Type: MineralProgress
     * @return Where they are on the way to the last one. Type: String
     */
    fun placeOf(resources: Resources, minerals: MineralProgress): String {
        val current = minerals.current ?: return if (minerals.isMastered) resources.getString(R.string.minerals_mastered)
            else resources.getString(R.string.minerals_top, Mineral.entries.size - minerals.collected.size)
        return resources.getString(R.string.home_jam_title, resources.getString(nameOf(current)), current.level, Mineral.entries.size)
    }

    /**
     * @param skill A skill. Type: JamSkill
     * @return One tip for playing it. Type: Int
     */
    @StringRes
    fun tipFor(skill: JamSkill): Int = when (skill) {
        JamSkill.OPEN_STRINGS -> R.string.jam_tip_open_strings
        JamSkill.SILENCE -> R.string.jam_tip_silence
        JamSkill.THIRD_FRET -> R.string.jam_tip_third_fret
        JamSkill.SECOND_FRET -> R.string.jam_tip_second_fret
        JamSkill.OFF_BEAT -> R.string.jam_tip_off_beat
        JamSkill.OCTAVES -> R.string.jam_tip_octaves
        JamSkill.MOVING_SHAPES -> R.string.jam_tip_moving_shapes
        JamSkill.UP_THE_NECK -> R.string.jam_tip_up_the_neck
        JamSkill.RUNNING_EIGHTHS -> R.string.jam_tip_running_eighths
        JamSkill.WALKING -> R.string.jam_tip_walking
        JamSkill.MAJOR_SOUND -> R.string.jam_tip_major_sound
        JamSkill.BLUE_NOTE -> R.string.jam_tip_blue_note
        JamSkill.DISCO_OCTAVES -> R.string.jam_tip_disco_octaves
        JamSkill.DRIVING_CHANGES -> R.string.jam_tip_driving_changes
        JamSkill.FULL_SPEED -> R.string.jam_tip_full_speed
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param turn A turn. Type: Turn
     * @return What is being played and why. Type: String
     */
    fun labelOf(resources: Resources, turn: Turn): String = when (turn.label) {
        TurnLabel.WARM_UP -> resources.getString(R.string.jam_label_warm_up)
        TurnLabel.NEW_SKILL -> resources.getString(R.string.jam_label_new_skill, resources.getString(nameOf(turn.riff.skill)))
        TurnLabel.REMATCH -> resources.getString(R.string.jam_label_rematch, turn.riff.name)
        TurnLabel.AGAIN -> resources.getString(R.string.jam_label_again, turn.riff.name)
        TurnLabel.SIMPLER -> resources.getString(R.string.jam_label_simpler)
        TurnLabel.ENCORE -> resources.getString(R.string.jam_label_encore, turn.riff.name)
        TurnLabel.NOTE_CALL -> resources.getString(R.string.jam_label_note_call, turn.riff.name)
        TurnLabel.NEW_RIFF -> turn.riff.name
    }

    /**
     * @param turn A turn. Type: Turn
     * @return The one line that says what to do, so nothing that follows is a surprise. Type: Int
     */
    @StringRes
    fun hintFor(turn: Turn): Int = when {
        turn.phase == TurnPhase.GET_READY -> R.string.jam_hint_get_ready
        turn.label == TurnLabel.NEW_SKILL || turn.label == TurnLabel.WARM_UP -> tipFor(turn.riff.skill)
        turn.hidesPlaces -> R.string.jam_hint_note_call
        turn.phase == TurnPhase.PLAY -> R.string.jam_hint_play
        turn.label == TurnLabel.SIMPLER -> R.string.jam_hint_simpler
        turn.label == TurnLabel.AGAIN -> R.string.jam_hint_again
        else -> R.string.jam_hint_listen
    }

    /**
     * @param mood How a set went. Type: SetMood
     * @return A headline for it. Type: Int
     */
    @StringRes
    fun headlineFor(mood: SetMood): Int = when (mood) {
        SetMood.TIGHT -> R.string.jam_recap_tight
        SetMood.GROOVING -> R.string.jam_recap_grooving
        SetMood.WARMING_UP -> R.string.jam_recap_warming_up
        SetMood.LOST_YOU -> R.string.jam_recap_lost_you
    }
}
