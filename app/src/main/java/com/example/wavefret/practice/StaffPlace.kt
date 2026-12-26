package com.example.wavefret.practice

/**
 * Where on a drawn lesson the player tapped.
 *
 * @property noteIndex Note in that column, or null after the end of the lesson. Type: Int?
 * @property stringIndex Nearest string, or null on a staff. Type: Int?
 * @property step Nearest line or space above the bottom line, or null on a tab. Type: Int?
 */
data class StaffPlace(val noteIndex: Int?, val stringIndex: Int? = null, val step: Int? = null)
