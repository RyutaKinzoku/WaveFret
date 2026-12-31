package com.example.wavefret.practice.hands

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.google.android.material.appbar.MaterialToolbar

/** Shows how to use the hands: one card before playing, or all of them to read again. */
class HandCardActivity : WaveFretActivity() {

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_hand_cards)
        findViewById<View>(R.id.handCardsRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.hands_title)
            setNavigationOnClickListener { finish() }
        }
        findViewById<View>(R.id.handCardDoneButton).setOnClickListener { finish() }
        val chosen = HandCard.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_CARD) }
        val cards = chosen?.let(::listOf) ?: HandCard.entries
        cards.forEach(::addCard)
        val store = HandCardStore(this)
        store.seen += cards
    }

    /**
     * @param card Card to add at the end. Type: HandCard
     * @return Unit
     */
    private fun addCard(card: HandCard) {
        val list = findViewById<ViewGroup>(R.id.handCards)
        val view = layoutInflater.inflate(R.layout.item_hand_card, list, false)
        view.findViewById<ImageView>(R.id.handCardImageView).setImageResource(card.picture)
        view.findViewById<TextView>(R.id.handCardCaptionTextView).apply {
            isVisible = card.caption != null
            card.caption?.let(::setText)
        }
        view.findViewById<TextView>(R.id.handCardTitleTextView).setText(card.title)
        view.findViewById<TextView>(R.id.handCardBodyTextView).setText(card.body)
        list.addView(view)
    }

    companion object {
        private const val EXTRA_CARD = "com.example.wavefret.practice.hands.CARD"

        /**
         * @param context Any context. Type: Context
         * @param card The one to show. Type: HandCard
         * @return Opens it. Type: Intent
         */
        fun intentFor(context: Context, card: HandCard): Intent = intentForAll(context).putExtra(EXTRA_CARD, card.name)

        /**
         * @param context Any context. Type: Context
         * @return Opens every card in one list. Type: Intent
         */
        fun intentForAll(context: Context): Intent = Intent(context, HandCardActivity::class.java)
    }
}
