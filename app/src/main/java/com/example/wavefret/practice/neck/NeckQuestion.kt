package com.example.wavefret.practice.neck

import com.example.wavefret.practice.TabNote

/** What the player is asked about a place on the neck. */
enum class NeckQuestionKind {
    /** A new place, shown with its name. */
    MEET,

    /** The name is given: play it on the string asked for. */
    FIND,

    /** The place is given: say which note it is. */
    NAME
}

/**
 * @property kind What is asked. Type: NeckQuestionKind
 * @property place Which place it is about. Type: TabNote
 */
data class NeckQuestion(val kind: NeckQuestionKind, val place: TabNote)
