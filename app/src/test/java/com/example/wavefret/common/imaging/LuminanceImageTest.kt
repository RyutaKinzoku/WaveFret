package com.example.wavefret.common.imaging

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LuminanceImageTest {

    @Test
    fun darkInkOnLightPaperIsInk() {
        val image = LuminanceImage(4, 1, intArrayOf(20, 230, 230, 230)).toBinaryImage(inkIsLight = false)

        assertTrue(image.isInk(0, 0))
        assertFalse(image.isInk(1, 0))
    }

    @Test
    fun lightInkOnADarkBackgroundIsInkWhenInkIsLight() {
        val image = LuminanceImage(4, 1, intArrayOf(230, 20, 20, 20)).toBinaryImage(inkIsLight = true)

        assertTrue(image.isInk(0, 0))
        assertFalse(image.isInk(1, 0))
    }

    /**
     * @return A 200×100 dark frame with a white panel (x 20–179, y 10–89) ruled with two faint
     *     grey lines at rows 40 and 60 and holding one dark digit-sized block. Type: LuminanceImage
     */
    private fun faintlyRuledPanelFrame() = LuminanceImage(200, 100, IntArray(200 * 100) { index ->
        val x = index % 200
        val y = index / 200
        when {
            x !in 20..179 || y !in 10..89 -> 25
            x in 100..106 && y in 45..55 -> 30
            y == 40 || y == 60 -> 234
            else -> 238
        }
    })

    @Test
    fun faintLinesRuledAcrossAPanelAreInk() {
        val image = faintlyRuledPanelFrame().toRuledPanelBinaryImage(PixelRegion(20, 10, 179, 89))

        assertTrue((20..179).all { x -> image.isInk(x, 40) && image.isInk(x, 60) })
        assertFalse(image.isInk(50, 50))
    }

    @Test
    fun darkWritingInAPanelIsInk() {
        val image = faintlyRuledPanelFrame().toRuledPanelBinaryImage(PixelRegion(20, 10, 179, 89))

        assertTrue(image.isInk(103, 50))
    }

    @Test
    fun nothingOutsideThePanelIsInk() {
        val image = faintlyRuledPanelFrame().toRuledPanelBinaryImage(PixelRegion(20, 10, 179, 89))

        assertFalse(image.isInk(5, 40))
        assertFalse(image.isInk(100, 95))
    }

    @Test
    fun lightInkTurnsDarkWhenInkIsLight() {
        val image = LuminanceImage(4, 1, intArrayOf(230, 20, 20, 20)).withInkDark(inkIsLight = true)

        assertTrue(image.luminance[0] < image.luminance[1])
    }

    @Test
    fun aFrameIsDarkWhenMostOfItIsDark() {
        assertTrue(LuminanceImage(4, 1, intArrayOf(230, 20, 20, 20)).isMostlyDark)
        assertFalse(LuminanceImage(4, 1, intArrayOf(20, 230, 230, 230)).isMostlyDark)
    }
}
