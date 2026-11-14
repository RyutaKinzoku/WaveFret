package com.example.wavefret.practice.songsearch

/**
 * The song path: songs that build bass skills one at a time, grouped into
 * stages and listed in teaching order within each stage.
 */
object SongsToLearn {

    /** Every song, stage by stage, in teaching order. Type: List<SongToLearn> */
    val all: List<SongToLearn> = listOf(
        SongToLearn("Stand By Me", "Ben E. King", "Foundational circular pattern and chord structure", LearningStage.FOUNDATIONS),
        SongToLearn("Seven Nation Army", "The White Stripes", "Single-string movement and confidence builder", LearningStage.FOUNDATIONS),
        SongToLearn("Another One Bites the Dust", "Queen", "Staccato notes and using silence for groove", LearningStage.FOUNDATIONS),
        SongToLearn("Stayin' Alive", "Bee Gees", "Consistent disco pulse and hammer-ons", LearningStage.FOUNDATIONS),
        SongToLearn("Gravity", "Hazbin Hotel", "Sustaining long notes and controlling acoustic resonance", LearningStage.FOUNDATIONS),

        SongToLearn("Billie Jean", "Michael Jackson", "Pure endurance and steady tempo", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Love in a Bottle", "Hazbin Hotel", "Smooth groove and rhythmic feel", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Sunshine of Your Love", "Cream", "Classic blues-rock riff and finger stretching", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Independent Together", "Stevonnie (Steven Universe)", "Fluid melodic line", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("I'm Just Your Problem", "Marceline (Adventure Time)", "String skipping and rhythmic phrasing", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Come Together", "The Beatles", "Mastering slides on acoustic strings", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Bonetrousle", "Undertale", "Fast, short staccato notes", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Losin' Streak", "Hazbin Hotel", "Showtune tempo shifts", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("What Am I to You", "Marceline (Adventure Time)", "Bouncy rhythm and agility", LearningStage.GROOVE_AND_FEEL),
        SongToLearn("Fry Song (Daddy, Why Did You Eat My Fries?)", "Marceline (Adventure Time)", "Introduces double-stops and chords", LearningStage.GROOVE_AND_FEEL),

        SongToLearn("Why Don't You Do Right?", "Jazz standard", "Gateway to swing and jazz blues", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Fly Me to the Moon", "Frank Sinatra", "Introductory walking bass", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("It's Over, Isn't It?", "Steven Universe", "Broadway and jazz chord arpeggios and dynamics", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Loser, Baby", "Hazbin Hotel", "Swing-blues groove", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Autumn Leaves", "Jazz standard", "Essential walking bass workout", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Under the Bridge", "Red Hot Chili Peppers", "Melodic 90s phrasing", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Heartache", "Undertale", "Navigating fast 3/4 time", LearningStage.SWING_AND_WALKING_BASS),
        SongToLearn("Perry the Platypus Theme", "Phineas and Ferb", "Blues scales and spy-jazz walks", LearningStage.SWING_AND_WALKING_BASS),

        SongToLearn("Smells Like Teen Spirit", "Nirvana", "Dynamic control between quiet verses and loud choruses", LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Disobedient", "Pearl & Sadie (Steven Universe)", "Punk-rock attitude and aggressive plucking", LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Beat It", "Michael Jackson", "Fast, technical riff requiring strict string muting", LearningStage.DYNAMICS_AND_SPEED),
        SongToLearn("Death by Glamour", "Undertale", "High-speed disco and funk agility test", LearningStage.DYNAMICS_AND_SPEED)
    )

    /**
     * @param stage A stage of the path. Type: LearningStage
     * @return Its songs in teaching order. Type: List<SongToLearn>
     */
    fun inStage(stage: LearningStage): List<SongToLearn> = all.filter { it.stage == stage }
}
