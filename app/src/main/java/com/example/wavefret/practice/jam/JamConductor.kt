package com.example.wavefret.practice.jam

import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/**
 * Runs a set the way a good bandleader would. Every go is a round with the
 * same three parts: the band plays exactly what it will ask for, counts one
 * bar, and the player plays it once. Nailing it brings the next
 * one, a fair try gets another go, and a hard one is stripped to its bones
 * and built back up, with a riff from an earlier skill after it if it still
 * got away. The level settles where most riffs are nailed, a set brings at
 * most one new skill, and it ends on a riff the player can play.
 *
 * While the player's level is still to be found, only that matters: two
 * clean riffs in a row go up two levels, two missed ones go down two.
 *
 * @property composer Writes the riffs. Type: RiffComposer
 * @property random Chooses the grooves. Type: Random
 * @param startingLevel The player's level when the set starts. Type: Double
 * @property isPlacing Whether this set has to find the player's level. Type: Boolean
 */
class JamConductor(
    private val composer: RiffComposer,
    private val random: Random,
    startingLevel: Double,
    private val isPlacing: Boolean = false
) {

    /** The player's level now; its whole part is the newest skill they are learning. Type: Double */
    var level: Double = startingLevel
        private set

    /** Riffs nailed in this set, in order. Type: List<Turn> */
    val nailed: List<Turn> get() = nailedTurns

    private val nailedTurns = mutableListOf<Turn>()
    private val rematches = ArrayDeque<Pair<Int, Riff>>()
    private val grooves = Groove.entries.shuffled(random)
    private val highestLevel = if (isPlacing) JamSkill.entries.size.toDouble() else minOf(startingLevel.toInt() + MOST_GAIN, HIGHEST_LEVEL)
    private var introducedLevel = startingLevel.toInt()
    private var layers = FEWEST_LAYERS
    private var firstTryStreak = 0

    /** Clean riffs in a row, or missed ones when negative. */
    private var placingStreak = 0
    private var isCardHeard = false
    private var card = 0
    private var goes = 0
    private var bestShare = 0.0
    private var hasTriedSimpler = false
    private var needsAnEasierRiff = false
    private val round = ArrayDeque<Turn>()
    private lateinit var current: Turn
    private lateinit var fullRiff: Riff
    private lateinit var pulse: Pulse

    /**
     * @param finished How the turn just played went, if it was the player's; null after listening and at the start. Type: TurnScore?
     * @return What to play next, or null when the set is over. Type: Turn?
     */
    fun nextTurn(finished: TurnScore?): Turn? {
        if (round.isEmpty()) {
            when {
                card == 0 -> nextCard()
                current.label == TurnLabel.ENCORE -> return null
                else -> afterPlaying(finished ?: TurnScore(0, 0))
            }
        }
        return round.removeFirst().also { current = it }
    }

    /**
     * Gives the player another go at this riff in some form, or the next one.
     *
     * @param score How the player's turn went. Type: TurnScore
     * @return Unit
     */
    private fun afterPlaying(score: TurnScore) {
        isCardHeard = isCardHeard || score.isHeard
        if (current.label == TurnLabel.SIMPLER) {
            if (score.share >= FAIR_SHARE) startRound(TurnLabel.AGAIN, fullRiff) else finishCard(isNailed = false)
            return
        }
        bestShare = maxOf(bestShare, score.share)
        val bones = fullRiff.simplified()
        when {
            score.share >= NAILED_SHARE -> finishCard(isNailed = true)
            goes >= MOST_GOES -> finishCard(isNailed = false)
            score.share >= FAIR_SHARE -> startRound(TurnLabel.AGAIN, fullRiff)
            hasTriedSimpler || bones == fullRiff -> finishCard(isNailed = false)
            else -> {
                hasTriedSimpler = true
                startRound(TurnLabel.SIMPLER, bones)
            }
        }
    }

    /**
     * Takes in how the riff went and moves on to the next one.
     *
     * @param isNailed True if the riff was played well. Type: Boolean
     * @return Unit
     */
    private fun finishCard(isNailed: Boolean) {
        val isFirstTry = isNailed && goes == 1
        if (isNailed) nailedTurns += current else if (bestShare < FAIR_SHARE && card > 1 && !fullRiff.isNoteCall) rematches.addLast(card + CARDS_UNTIL_REMATCH to fullRiff)
        layers = (layers + if (isNailed) 1 else if (bestShare < FAIR_SHARE) -1 else 0).coerceIn(FEWEST_LAYERS, BandCue.FULL_BAND)
        if (card > 1) level = (level + if (isPlacing) placingChange(isNailed, isFirstTry) else levelChange(isNailed, isFirstTry)).coerceIn(1.0, highestLevel)
        firstTryStreak = if (isFirstTry) firstTryStreak + 1 else 0
        needsAnEasierRiff = !isNailed && !fullRiff.isNoteCall && !isPlacing
        nextCard(opensWithCrash = isNailed)
    }

    /**
     * @param isNailed True if the riff was played well. Type: Boolean
     * @param isFirstTry True if it was at the first go. Type: Boolean
     * @return How far to move towards the player's level. Type: Double
     */
    private fun placingChange(isNailed: Boolean, isFirstTry: Boolean): Double {
        placingStreak = when {
            isFirstTry -> maxOf(placingStreak, 0) + 1
            isNailed || !isCardHeard -> 0
            else -> minOf(placingStreak, 0) - 1
        }
        if (abs(placingStreak) < PLACING_RIFFS) return 0.0
        return (PLACING_STEP * placingStreak.sign).also { placingStreak = 0 }
    }

    /**
     * Riffs that practise the newest skill raise the level most, and a second
     * one nailed at first sight raises it faster. One that got away costs more
     * than one nailed brings, so the level only rises while most are nailed.
     * Called notes are a different ability, so missing them costs nothing;
     * neither does a riff during which no string was heard.
     *
     * @param isNailed True if the riff was played well. Type: Boolean
     * @param isFirstTry True if it was at the first go. Type: Boolean
     * @return How much to change the level by. Type: Double
     */
    private fun levelChange(isNailed: Boolean, isFirstTry: Boolean): Double {
        if (!isCardHeard) return 0.0
        val change = when {
            isFirstTry -> FIRST_TRY_GAIN * (1 + minOf(firstTryStreak, LONGEST_STREAK_BONUS))
            isNailed -> NAILED_GAIN
            bestShare >= FAIR_SHARE -> -FAIR_LOSS
            else -> -BEATEN_LOSS
        }
        if (fullRiff.isNoteCall) return maxOf(change, 0.0) * REVIEW_SHARE
        val isNewestSkill = fullRiff.skill == JamSkill.forLevel(level.toInt())
        return if (isNewestSkill || change < 0) change else change * REVIEW_SHARE
    }

    /**
     * Starts the set's next riff, or the encore.
     *
     * @param opensWithCrash True to celebrate the riff just nailed. Type: Boolean
     * @return Unit
     */
    private fun nextCard(opensWithCrash: Boolean = false) {
        card++
        goes = 0
        bestShare = 0.0
        hasTriedSimpler = false
        isCardHeard = false
        if (card >= CARDS) {
            encore()
            return
        }
        if ((card - 1) % CARDS_PER_GROOVE == 0) pulse = grooveNow().let { Pulse(it.tempoAt(level.toInt()), it.swing) }
        val (label, riff) = nextRiff()
        fullRiff = riff
        startRound(label, riff, opensWithCrash)
    }

    /** @return What to play next and why. Type: Pair<TurnLabel, Riff> */
    private fun nextRiff(): Pair<TurnLabel, Riff> {
        if (card == 1) return TurnLabel.WARM_UP to composer.warmUp()
        if (JamSkill.forLevel(level.toInt()).level > introducedLevel) {
            introducedLevel = level.toInt()
            return TurnLabel.NEW_SKILL to composer.composeFor(JamSkill.forLevel(introducedLevel))
        }
        // Neither an old riff nor a called note says anything about the level
        if (isPlacing) return TurnLabel.NEW_RIFF to composer.compose(level.toInt())
        if (card == NOTE_CALL_CARD) return TurnLabel.NOTE_CALL to composer.noteCall(level.toInt())
        val easierSkills = JamSkill.entries.take(JamSkill.forLevel(level.toInt()).ordinal).takeLast(EASIER_SKILLS)
        if (needsAnEasierRiff && easierSkills.isNotEmpty()) return TurnLabel.NEW_RIFF to composer.composeFor(easierSkills.random(random))
        val rematch = rematches.firstOrNull()?.takeIf { (dueCard, _) -> card >= dueCard }
        if (rematch != null) return TurnLabel.REMATCH to rematches.removeFirst().second
        return TurnLabel.NEW_RIFF to composer.compose(level.toInt())
    }

    /**
     * Ends the set on its fullest nailed riff, or the warm-up, with everyone playing.
     *
     * @return Unit
     */
    private fun encore() {
        fullRiff = nailedTurns.filterNot { it.riff.isNoteCall }.maxByOrNull { it.riff.notes.size }?.riff ?: composer.warmUp()
        layers = BandCue.FULL_BAND
        startRound(TurnLabel.ENCORE, fullRiff, opensWithCrash = true)
    }

    /**
     * Lines up one go: hear the riff, get ready, play it.
     *
     * @param label Why it is played now. Type: TurnLabel
     * @param riff What is heard and then asked for. Type: Riff
     * @param opensWithCrash True to start on a cymbal. Type: Boolean
     * @return Unit
     */
    private fun startRound(label: TurnLabel, riff: Riff, opensWithCrash: Boolean = false) {
        if (label != TurnLabel.SIMPLER) goes++
        TurnPhase.entries.mapTo(round) { phase ->
            Turn(label, riff, grooveNow(), pulse, BandCue(layers, phase, opensWithCrash && phase == TurnPhase.LISTEN), card)
        }
    }

    /** @return The groove of this part of the set. Type: Groove */
    private fun grooveNow(): Groove = grooves[(minOf(card, CARDS - 1) - 1) / CARDS_PER_GROOVE % grooves.size]

    companion object {
        /** Riffs in a set, the encore included: two to five minutes. Type: Int */
        const val CARDS = 6

        private const val CARDS_PER_GROOVE = 2

        /** After two riffs, so the hands are warm; a new skill goes first. */
        private const val NOTE_CALL_CARD = 4
        private const val CARDS_UNTIL_REMATCH = 3
        private const val MOST_GOES = 2
        private const val FEWEST_LAYERS = 1

        private const val NAILED_SHARE = 0.85
        private const val FAIR_SHARE = 0.5

        /** One past the last skill: everything is finished. */
        private val HIGHEST_LEVEL = JamSkill.entries.size + 1.0

        /** Added to the starting skill's level: up to the next skill, but not the one after. */
        private const val MOST_GAIN = 1.9
        private const val EASIER_SKILLS = 2
        private const val FIRST_TRY_GAIN = 0.2
        private const val LONGEST_STREAK_BONUS = 1
        private const val NAILED_GAIN = 0.1
        private const val FAIR_LOSS = 0.15
        private const val BEATEN_LOSS = 0.3
        private const val REVIEW_SHARE = 0.1
        private const val PLACING_RIFFS = 2
        private const val PLACING_STEP = 2.0
    }
}
