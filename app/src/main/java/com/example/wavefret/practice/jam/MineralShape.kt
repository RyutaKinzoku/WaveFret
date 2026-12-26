package com.example.wavefret.practice.jam

import androidx.annotation.DrawableRes
import com.example.wavefret.R

/**
 * What a mineral looks like, so they differ by more than colour.
 *
 * @property fillId Its body. Type: Int
 * @property edgesId Its outline and edges. Type: Int
 * @property bottomLevel Clip level at which its picture starts to fill, so 20% looks like 20% of it. Type: Int
 * @property topLevel Clip level at which it is full. Type: Int
 */
enum class MineralShape(@param:DrawableRes val fillId: Int, @param:DrawableRes val edgesId: Int, val bottomLevel: Int, val topLevel: Int) {
    /** A rough lump. */
    ROCK(R.drawable.ic_rock_fill, R.drawable.ic_rock_edges, bottomLevel = 1_500, topLevel = 8_000),

    /** A bar. */
    METAL(R.drawable.ic_metal_fill, R.drawable.ic_metal_edges, bottomLevel = 2_250, topLevel = 7_000),

    /** A crystal as it grows. */
    CRYSTAL(R.drawable.ic_crystal_fill, R.drawable.ic_crystal_edges, bottomLevel = 750, topLevel = 9_250),

    /** A cut stone. */
    GEM(R.drawable.ic_mineral_fill, R.drawable.ic_mineral_edges, bottomLevel = 1_250, topLevel = 8_500)
}
