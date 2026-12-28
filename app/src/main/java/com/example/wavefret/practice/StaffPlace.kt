package com.example.wavefret.practice

/**
 * Where on a drawn lesson the player tapped.
 *
 * @property noteIndex Note in that column, or null after the end of the lesson. Type: Int?
 * @property stringIndex Nearest string, or null on a staff. Type: Int?
 * @property step Nearest line or space above the bottom line, or null on a tab. Type: Int?
 * @property restBefore Note that the tapped rest comes before, one past the last for a rest at the end; null for no rest. Type: Int?
 * @property restPart Which one it is of the rests there, 0 being the first. Type: Int
 */
data class StaffPlace(val noteIndex: Int?, val stringIndex: Int? = null, val step: Int? = null, val restBefore: Int? = null, val restPart: Int = 0)
