package com.example.wavefret.common.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaperPanelFinderTest {

    private val finder = PaperPanelFinder()

    /**
     * @param width Frame width. Type: Int
     * @param height Frame height. Type: Int
     * @param panel Light area, or null for none. Type: PixelRegion?
     * @return A dark frame with the light panel. Type: LuminanceImage
     */
    private fun darkFrameWith(width: Int, height: Int, panel: PixelRegion?) =
        LuminanceImage(width, height, IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (panel != null && x in panel.left..panel.right && y in panel.top..panel.bottom) 238 else 25
        })

    @Test
    fun findsTheLightPanelLaidOverADarkVideo() {
        val panel = PixelRegion(40, 30, 560, 130)

        assertEquals(panel, finder.find(darkFrameWith(600, 300, panel)))
    }

    @Test
    fun aDarkFrameHasNoPanel() {
        assertNull(finder.find(darkFrameWith(600, 300, panel = null)))
    }

    @Test
    fun aSmallLightSpotIsNotAPanel() {
        assertNull(finder.find(darkFrameWith(600, 300, PixelRegion(280, 140, 300, 150))))
    }
}
