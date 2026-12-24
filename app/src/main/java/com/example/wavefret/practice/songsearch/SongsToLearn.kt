package com.example.wavefret.practice.songsearch

import com.example.wavefret.R

/**
 * The song path: songs that build bass skills one at a time, grouped into
 * stages and listed in teaching order within each stage.
 */
object SongsToLearn {

    /** Every song, stage by stage, in teaching order. Type: List<SongToLearn> */
    val all: List<SongToLearn> = listOf(
        SongToLearn("Stand By Me", "Ben E. King", R.string.focus_stand_by_me, LearningStage.FOUNDATIONS),
        SongToLearn("Seven Nation Army", "The White Stripes", R.string.focus_seven_nation_army, LearningStage.FOUNDATIONS),
        SongToLearn("Another One Bites the Dust", "Queen", R.string.focus_another_one_bites_the_dust, LearningStage.FOUNDATIONS),
        SongToLearn("Stayin' Alive", "Bee Gees", R.string.focus_stayin_alive, LearningStage.FOUNDATIONS),
        SongToLearn("Gravity", "Hazbin Hotel", R.string.focus_gravity, LearningStage.FOUNDATIONS),

        SongToLearn("Billie Jean", "Michael Jackson", R.string.focus_billie_jean, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Love in a Bottle", "Hazbin Hotel", R.string.focus_love_in_a_bottle, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Sunshine of Your Love", "Cream", R.string.focus_sunshine_of_your_love, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Independent Together", "Stevonnie (Steven Universe)", R.string.focus_independent_together, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("I'm Just Your Problem", "Marceline (Adventure Time)", R.string.focus_just_your_problem, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Come Together", "The Beatles", R.string.focus_come_together, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Bonetrousle", "Undertale", R.string.focus_bonetrousle, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Losin' Streak", "Hazbin Hotel", R.string.focus_losin_streak, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("What Am I to You", "Marceline (Adventure Time)", R.string.focus_what_am_i_to_you, LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Fry Song (Daddy, Why Did You Eat My Fries?)", "Marceline (Adventure Time)", R.string.focus_fry_song, LearningStage.GROOVE_AND_FEEL),

        SongToLearn("Why Don't You Do Right?", "Jazz standard", R.string.focus_why_dont_you_do_right, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Fly Me to the Moon", "Frank Sinatra", R.string.focus_fly_me_to_the_moon, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("It's Over, Isn't It?", "Steven Universe", R.string.focus_its_over_isnt_it, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Loser, Baby", "Hazbin Hotel", R.string.focus_loser_baby, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Autumn Leaves", "Jazz standard", R.string.focus_autumn_leaves, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Under the Bridge", "Red Hot Chili Peppers", R.string.focus_under_the_bridge, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Heartache", "Undertale", R.string.focus_heartache, LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Perry the Platypus Theme", "Phineas and Ferb", R.string.focus_perry_the_platypus, LearningStage.SWING_AND_WALKING_BASS),

        SongToLearn("Smells Like Teen Spirit", "Nirvana", R.string.focus_smells_like_teen_spirit, LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Disobedient", "Pearl & Sadie (Steven Universe)", R.string.focus_disobedient, LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Beat It", "Michael Jackson", R.string.focus_beat_it, LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Death by Glamour", "Undertale", R.string.focus_death_by_glamour, LearningStage.DYNAMICS_AND_SPEED)
    )

    /**
     * @param stage A stage of the path. Type: LearningStage
     * @return Its songs in teaching order. Type: List<SongToLearn>
     */
    fun inStage(stage: LearningStage): List<SongToLearn> = all.filter { it.stage == stage }
}
