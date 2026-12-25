package com.example.wavefret.practice.jam

import android.content.Context
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import androidx.annotation.ColorRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import com.example.wavefret.R
import com.google.android.material.color.MaterialColors

/** Draws a mineral as a gem that fills from the bottom as its level gets done. */
object MineralGem {

    private const val FULL_PERCENT = 100

    /** Where the gem's tip and top are in its picture, as clip levels, so 20% looks like 20% of the gem. */
    private const val TIP_CLIP_LEVEL = 1_250
    private const val TOP_CLIP_LEVEL = 8_500

    /**
     * @param context Themed context. Type: Context
     * @param mineral Which one. Type: Mineral
     * @param progress What the player has collected. Type: MineralProgress
     * @return The gem: full if collected, part full if in progress, empty if still ahead. Type: Drawable
     */
    fun of(context: Context, mineral: Mineral, progress: MineralProgress): Drawable {
        val percent = when (mineral) {
            in progress.collected -> FULL_PERCENT
            progress.current -> progress.percent
            else -> 0
        }
        val fill = tinted(context, R.drawable.ic_mineral_fill, ContextCompat.getColor(context, colorOf(mineral)))
        val edgeColor = MaterialColors.getColor(context, if (percent > 0) com.google.android.material.R.attr.colorOnSurfaceVariant else com.google.android.material.R.attr.colorOutline, 0)
        val clip = ClipDrawable(fill, Gravity.BOTTOM, ClipDrawable.VERTICAL)
        clip.level = if (percent == 0) 0 else TIP_CLIP_LEVEL + (TOP_CLIP_LEVEL - TIP_CLIP_LEVEL) * percent / FULL_PERCENT
        return LayerDrawable(arrayOf(clip, tinted(context, R.drawable.ic_mineral_edges, edgeColor)))
    }

    /**
     * @param context Themed context. Type: Context
     * @param drawableId What to draw. Type: Int
     * @param color Its colour. Type: Int
     * @return It in that colour, without changing other uses. Type: Drawable
     */
    private fun tinted(context: Context, drawableId: Int, color: Int): Drawable =
        AppCompatResources.getDrawable(context, drawableId)!!.mutate().apply { setTint(color) }

    /**
     * @param mineral A mineral. Type: Mineral
     * @return Its colour. Type: Int
     */
    @ColorRes
    private fun colorOf(mineral: Mineral): Int = when (mineral) {
        Mineral.SALT -> R.color.mineral_salt
        Mineral.COAL -> R.color.mineral_coal
        Mineral.IRON -> R.color.mineral_iron
        Mineral.COPPER -> R.color.mineral_copper
        Mineral.QUARTZ -> R.color.mineral_quartz
        Mineral.SILVER -> R.color.mineral_silver
        Mineral.AMETHYST -> R.color.mineral_amethyst
        Mineral.GOLD -> R.color.mineral_gold
        Mineral.GARNET -> R.color.mineral_garnet
        Mineral.AQUAMARINE -> R.color.mineral_aquamarine
        Mineral.OPAL -> R.color.mineral_opal
        Mineral.SAPPHIRE -> R.color.mineral_sapphire
        Mineral.EMERALD -> R.color.mineral_emerald
        Mineral.RUBY -> R.color.mineral_ruby
        Mineral.DIAMOND -> R.color.mineral_diamond
    }
}
