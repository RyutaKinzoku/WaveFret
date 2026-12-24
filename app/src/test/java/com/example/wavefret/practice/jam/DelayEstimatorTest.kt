package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Test

class DelayEstimatorTest {

    @Test
    fun itSettlesOnThePlayersUsualOffsetIgnoringTheOddSlip() {
        val estimator = DelayEstimator(startingSeconds = 0.0)
        listOf(0.12, 0.13, 0.11, 0.4, 0.12, 0.12).forEach(estimator::onHit)

        estimator.settle()

        assertEquals(0.12, estimator.seconds, 1e-9)
    }

    @Test
    fun aFewHitsAreNotEnoughToChangeAnything() {
        val estimator = DelayEstimator(startingSeconds = 0.05)
        listOf(0.1, 0.1).forEach(estimator::onHit)

        estimator.settle()

        assertEquals(0.05, estimator.seconds, 1e-9)
    }

    @Test
    fun laterCorrectionsAddToWhatItAlreadyLearned() {
        val estimator = DelayEstimator(startingSeconds = 0.1)
        repeat(4) { estimator.onHit(0.02) }
        estimator.settle()
        repeat(4) { estimator.onHit(0.0) }
        estimator.settle()

        assertEquals(0.12, estimator.seconds, 1e-9)
    }

    @Test
    fun itNeverLearnsADelayNoPhoneHas() {
        val estimator = DelayEstimator(startingSeconds = 0.4)
        repeat(4) { estimator.onHit(0.4) }
        estimator.settle()

        assertEquals(DelayEstimator.LONGEST_SECONDS, estimator.seconds, 1e-9)
    }
}
