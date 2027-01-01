package com.example.wavefret.practice.neck

import com.example.wavefret.practice.TabNote

/**
 * Steps of learning the neck: each string's plain notes, then the notes
 * between them, then further up.
 *
 * Up to the 4th fret every pitch has one place only, so what the microphone
 * hears tells the string too. Higher up it doesn't.
 *
 * @property places What the step teaches. Type: List<TabNote>
 */
enum class NeckLevel(val places: List<TabNote>) {
    E_STRING(listOf(0, 1, 3).map { TabNote(0, it) }),
    A_STRING(listOf(0, 2, 3).map { TabNote(1, it) }),
    D_STRING(listOf(0, 2, 3).map { TabNote(2, it) }),
    G_STRING(listOf(0, 2, 4).map { TabNote(3, it) }),
    SHARPS_AND_FLATS(listOf(0 to 2, 0 to 4, 1 to 1, 1 to 4, 2 to 1, 2 to 4, 3 to 1, 3 to 3).map { (string, fret) -> TabNote(string, fret) }),
    UP_TO_FRET_12((0..3).flatMap { string -> (5..12).map { TabNote(string, it) } }.filter { '/' !in NeckPlaces.nameOf(it) })
}
