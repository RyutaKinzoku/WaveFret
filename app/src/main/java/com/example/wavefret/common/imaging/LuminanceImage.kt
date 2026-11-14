package com.example.wavefret.common.imaging

/**
 * The brightness of every pixel of a picture (a video frame, a photo),
 * before it is split into ink and paper.
 *
 * @property width Width in pixels. Type: Int
 * @property height Height in pixels. Type: Int
 * @property luminance Brightness of each pixel, row by row, 0 black to 255 white. Type: IntArray
 */
class LuminanceImage(val width: Int, val height: Int, val luminance: IntArray) {

    init {
        require(luminance.size == width * height) { "There must be one luminance value per pixel" }
    }

    /** True if more than half the picture is darker than mid-grey, as with a white tab on a dark background. Type: Boolean */
    val isMostlyDark: Boolean get() = luminance.count { it < MID_GREY } * 2 > luminance.size

    /**
     * @param inkIsLight True when the writing is lighter than its background (white on black). Type: Boolean
     * @return The picture with its writing dark and its background light: inverted when the ink is light, else this picture. Type: LuminanceImage
     */
    fun withInkDark(inkIsLight: Boolean): LuminanceImage =
        if (inkIsLight) LuminanceImage(width, height, IntArray(luminance.size) { WHITE - luminance[it] }) else this

    /**
     * @param inkIsLight True when the writing is lighter than its background (white on black). Type: Boolean
     * @return The picture as ink and paper, with the ink level chosen close to the background's tone. Type: BinaryImage
     */
    fun toBinaryImage(inkIsLight: Boolean): BinaryImage {
        val darkness = withInkDark(inkIsLight).luminance
        return BinaryImage.fromLuminance(width, height, darkness, InkThreshold.lenient(darkness))
    }

    /**
     * Splits one light panel of the picture (dark writing on it) into ink and
     * paper, with its ink level taken from the panel alone, and counts as
     * ink every row ruled with a faint line across the panel (a row a little
     * darker than the rows around it), so pale staff lines drawn over a video
     * are found. Everything outside the panel is paper.
     *
     * @param panel The light panel, as found by [PaperPanelFinder]. Type: PixelRegion
     * @return The picture as ink and paper. Type: BinaryImage
     */
    fun toRuledPanelBinaryImage(panel: PixelRegion): BinaryImage {
        val image = BinaryImage.blank(width, height)
        val panelLuminance = IntArray(panel.width * panel.height) { index ->
            luminance[(panel.top + index / panel.width) * width + panel.left + index % panel.width]
        }
        val inkThreshold = InkThreshold.lenient(panelLuminance)
        for (y in panel.top..panel.bottom) for (x in panel.left..panel.right) {
            if (luminance[y * width + x] < inkThreshold) image.setInk(x, y, true)
        }

        val rowMedians = (0 until panel.height).map { row ->
            panelLuminance.copyOfRange(row * panel.width, (row + 1) * panel.width).apply { sort() }[panel.width / 2]
        }
        for (row in PANEL_EDGE_ROWS until panel.height - PANEL_EDGE_ROWS) {
            val nearbyRows = rowMedians.subList(maxOf(0, row - LINE_WINDOW_ROWS), minOf(panel.height, row + LINE_WINDOW_ROWS + 1))
            val background = nearbyRows.sorted()[nearbyRows.size / 2]
            if (rowMedians[row] <= background - FAINT_LINE_CONTRAST) {
                for (x in panel.left..panel.right) image.setInk(x, panel.top + row, true)
            }
        }
        return image
    }

    private companion object {
        const val MID_GREY = 128
        const val WHITE = 255
        const val FAINT_LINE_CONTRAST = 2
        const val LINE_WINDOW_ROWS = 6
        const val PANEL_EDGE_ROWS = 2
    }
}
