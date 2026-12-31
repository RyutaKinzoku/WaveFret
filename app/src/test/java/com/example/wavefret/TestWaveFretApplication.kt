package com.example.wavefret

import com.example.wavefret.practice.hands.HandCard
import com.example.wavefret.practice.hands.HandCardStore

/** The app of someone who has seen every hand card, so that other tests start on the screen they open. */
class TestWaveFretApplication : WaveFretApplication() {

    override fun onCreate() {
        super.onCreate()
        HandCardStore(this).seen = HandCard.entries.toSet()
    }
}
