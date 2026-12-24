package com.example.wavefret.practice.jam

import kotlin.random.Random

/**
 * Runs a set the way a good bandleader would. Every riff is played to the
 * player first and then handed over. Nailing it brings the next one at
 * once, a fair try gets another go, and a hard one is stripped to its bones
 * and built back up. The level follows the player, so there is always
 * something just within reach, and the set ends on a riff they can play.
 *
 * @property composer Writes the riffs. Type: RiffComposer
 * @property random Chooses the grooves. Type: Random
 * @param startingLevel The player's level when the set starts. Type: Double
 */
class JamConductor(private val composer: RiffComposer, random: Random, startingLevel: Double) {

    /** The player's level now; its whole part is the newest skill they are learning. Type: Double */
    var level: Double = startingLevel
        private set

    /** Riffs nailed in this set, in order. Type: List<Turn> */
    val nailed: List<Turn> get() = nailedTurns

    private val nailedTurns = mutableListOf<Turn>()
    private val rematches = ArrayDeque<Pair<Int, Riff>>()
    private val grooves = Groove.entries.shuffled(random)
    private var introducedLevel = startingLevel.toInt()
    private var layers = FEWEST_LAYERS
    private var firstTryStreak = 0
    private var card = 0
    private var goes = 0
    private var bestShare = 0.0
    private var hasTriedSimpler = false
    private lateinit var current: Turn
    private lateinit var fullRiff: Riff
    private lateinit var pulse: Pulse

    /**
     * @param finished How the turn just played went, if it was the player's; null after listening and at the start. Type: TurnScore?
     * @return What to play next, or null when the set is over. Type: Turn?
     */
    fun nextTurn(finished: TurnScore?): Turn? {
        val next = when {
            card == 0 -> nextCard()
            !current.isPlayersTurn -> handOver(TurnLabel.ANSWER, fullRiff)
            current.label == TurnLabel.ENCORE -> if (goes < ENCORE_GOES) handOver(TurnLabel.ENCORE, fullRiff) else null
            else -> afterPlaying(finished ?: TurnScore(0, 0))
        }
        if (next != null) current = next
        return next
    }

    /**
     * @param score How the player's turn went. Type: TurnScore
     * @return Another go at this riff in some form, or the next one. Type: Turn
     */
    private fun afterPlaying(score: TurnScore): Turn {
        if (current.label == TurnLabel.SIMPLER) {
            return if (score.share >= FAIR_SHARE) handOver(TurnLabel.AGAIN, fullRiff) else finishCard(isNailed = false)
        }
        bestShare = maxOf(bestShare, score.share)
        val bones = fullRiff.simplified()
        return when {
            score.share >= NAILED_SHARE -> finishCard(isNailed = true)
            goes >= MOST_GOES -> finishCard(isNailed = false)
            score.share >= FAIR_SHARE -> handOver(TurnLabel.AGAIN, fullRiff)
            hasTriedSimpler || bones == fullRiff -> finishCard(isNailed = false)
            else -> handOver(TurnLabel.SIMPLER, bones).also { hasTriedSimpler = true }
        }
    }

    /**
     * @param isNailed True if the riff was played well. Type: Boolean
     * @return The next riff, after taking in how this one went. Type: Turn
     */
    private fun finishCard(isNailed: Boolean): Turn {
        val isFirstTry = isNailed && goes == 1
        if (isNailed) nailedTurns += current else if (bestShare < FAIR_SHARE && card > 1) rematches.addLast(card + CARDS_UNTIL_REMATCH to fullRiff)
        layers = (layers + if (isNailed) 1 else if (bestShare < FAIR_SHARE) -1 else 0).coerceIn(FEWEST_LAYERS, BandCue.FULL_BAND)
        if (card > 1) level = (level + levelChange(isNailed, isFirstTry)).coerceIn(1.0, HIGHEST_LEVEL)
        firstTryStreak = if (isFirstTry) firstTryStreak + 1 else 0
        return nextCard(opensWithCrash = isNailed)
    }

    /**
     * Riffs that practise the newest skill move the level most, and a run of
     * riffs nailed at first sight moves it faster and faster, so someone who
     * already plays reaches their own level within a set.
     *
     * @param isNailed True if the riff was played well. Type: Boolean
     * @param isFirstTry True if it was at the first go. Type: Boolean
     * @return How much to change the level by. Type: Double
     */
    private fun levelChange(isNailed: Boolean, isFirstTry: Boolean): Double {
        val change = when {
            isFirstTry -> FIRST_TRY_GAIN * (1 + minOf(firstTryStreak, LONGEST_STREAK_BONUS))
            isNailed -> NAILED_GAIN
            bestShare >= FAIR_SHARE -> FAIR_GAIN
            else -> -BEATEN_LOSS
        }
        val isNewestSkill = fullRiff.skill == JamSkill.forLevel(level.toInt())
        return if (isNewestSkill || change < 0) change else change * REVIEW_SHARE
    }

    /**
     * @param opensWithCrash True to celebrate the riff just nailed. Type: Boolean
     * @return The band playing the set's next riff, or the encore. Type: Turn
     */
    private fun nextCard(opensWithCrash: Boolean = false): Turn {
        card++
        goes = 0
        bestShare = 0.0
        hasTriedSimpler = false
        if (card >= CARDS) return encore()
        if ((card - 1) % CARDS_PER_GROOVE == 0) pulse = grooveNow().let { Pulse(it.tempoAt(level.toInt()), it.swing) }
        val (label, riff) = nextRiff()
        fullRiff = riff
        return Turn(label, riff, grooveNow(), pulse, BandCue(layers, playsRiff = true, opensWithCrash = opensWithCrash, endsWithFill = true), card)
    }

    /** @return What to play next and why. Type: Pair<TurnLabel, Riff> */
    private fun nextRiff(): Pair<TurnLabel, Riff> {
        if (card == 1) return TurnLabel.WARM_UP to composer.warmUp()
        if (level.toInt() > introducedLevel) {
            introducedLevel = level.toInt()
            return TurnLabel.NEW_SKILL to composer.composeFor(JamSkill.forLevel(introducedLevel))
        }
        val rematch = rematches.firstOrNull()?.takeIf { (dueCard, _) -> card >= dueCard }
        if (rematch != null) return TurnLabel.REMATCH to rematches.removeFirst().second
        return TurnLabel.NEW_RIFF to composer.compose(level.toInt())
    }

    /** @return The fullest riff nailed in this set, or the warm-up, with everyone playing. Type: Turn */
    private fun encore(): Turn {
        fullRiff = nailedTurns.maxByOrNull { it.riff.notes.size }?.riff ?: composer.warmUp()
        layers = BandCue.FULL_BAND
        return handOver(TurnLabel.ENCORE, fullRiff, opensWithCrash = true)
    }

    /**
     * @param label Why the player plays it now. Type: TurnLabel
     * @param riff What they play. Type: Riff
     * @param opensWithCrash True to start on a cymbal. Type: Boolean
     * @return The player's turn. Type: Turn
     */
    private fun handOver(label: TurnLabel, riff: Riff, opensWithCrash: Boolean = false): Turn {
        if (label != TurnLabel.SIMPLER) goes++
        return Turn(label, riff, grooveNow(), pulse, BandCue(layers, opensWithCrash = opensWithCrash), card)
    }

    /** @return The groove of this part of the set. Type: Groove */
    private fun grooveNow(): Groove = grooves[(minOf(card, CARDS - 1) - 1) / CARDS_PER_GROOVE % grooves.size]

    companion object {
        /** Riffs in a set, the encore included: about three minutes. Type: Int */
        const val CARDS = 10

        private const val CARDS_PER_GROOVE = 3
        private const val CARDS_UNTIL_REMATCH = 3
        private const val ENCORE_GOES = 2
        private const val MOST_GOES = 3
        private const val FEWEST_LAYERS = 1

        private const val NAILED_SHARE = 0.85
        private const val FAIR_SHARE = 0.5

        private const val HIGHEST_LEVEL = 10.9
        private const val FIRST_TRY_GAIN = 0.2
        private const val LONGEST_STREAK_BONUS = 3
        private const val NAILED_GAIN = 0.15
        private const val FAIR_GAIN = 0.03
        private const val BEATEN_LOSS = 0.12
        private const val REVIEW_SHARE = 0.25
    }
}
