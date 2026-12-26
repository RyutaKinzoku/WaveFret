package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Test

class MineralShapeTest {

    @Test
    fun everyMineralLooksLikeWhatItIs() = assertEquals(
        mapOf(
            MineralShape.ROCK to listOf(Mineral.SALT, Mineral.COAL),
            MineralShape.METAL to listOf(Mineral.IRON, Mineral.COPPER, Mineral.SILVER, Mineral.GOLD),
            MineralShape.CRYSTAL to listOf(Mineral.QUARTZ, Mineral.AMETHYST, Mineral.GARNET, Mineral.AQUAMARINE, Mineral.OPAL),
            MineralShape.GEM to listOf(Mineral.SAPPHIRE, Mineral.EMERALD, Mineral.RUBY, Mineral.DIAMOND)
        ),
        Mineral.entries.groupBy { it.shape }
    )
}
