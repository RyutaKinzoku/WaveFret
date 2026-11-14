package com.example.wavefret.common.imaging

/**
 * Finds the panel of light "paper" laid over a picture, like the strip of
 * tab a bass cover shows on top of its video: the tallest band of rows that
 * are mostly light, narrowed to the columns that are light through most of
 * that band.
 *
 * @property paperLuminance Luminance from which a pixel counts as paper. Type: Int
 * @property minimumWidthShare Share of the picture's width a panel must cover. Type: Double
 * @property minimumRows Rows a panel must have at least. Type: Int
 */
class PaperPanelFinder(
    private val paperLuminance: Int = DEFAULT_PAPER_LUMINANCE,
    private val minimumWidthShare: Double = DEFAULT_MINIMUM_WIDTH_SHARE,
    private val minimumRows: Int = DEFAULT_MINIMUM_ROWS
) {

    /**
     * @param image Picture with its writing dark and its paper light. Type: LuminanceImage
     * @return The panel, or null when the picture has none. Type: PixelRegion?
     */
    fun find(image: LuminanceImage): PixelRegion? {
        val minimumWidth = (image.width * minimumWidthShare).toInt()
        val rows = longestRun(image.height) { y -> (0 until image.width).count { x -> isPaper(image, x, y) } >= minimumWidth }
            ?.takeIf { it.count() >= minimumRows } ?: return null
        val minimumPaperRows = rows.count() * COLUMN_PAPER_SHARE
        val columns = longestRun(image.width) { x -> rows.count { y -> isPaper(image, x, y) } >= minimumPaperRows }
            ?.takeIf { it.count() >= minimumWidth } ?: return null
        return PixelRegion(columns.first, rows.first, columns.last, rows.last)
    }

    /**
     * @param image Picture. Type: LuminanceImage
     * @param x Column. Type: Int
     * @param y Row. Type: Int
     * @return True if the pixel is light enough to be paper. Type: Boolean
     */
    private fun isPaper(image: LuminanceImage, x: Int, y: Int): Boolean = image.luminance[y * image.width + x] >= paperLuminance

    /**
     * @param size Number of positions. Type: Int
     * @param qualifies Whether a position belongs in a run. Type: (Int) -> Boolean
     * @return The longest run of qualifying positions, or null if none qualifies. Type: IntRange?
     */
    private fun longestRun(size: Int, qualifies: (Int) -> Boolean): IntRange? {
        var longest: IntRange? = null
        var runStart = -1
        for (position in 0..size) {
            val inRun = position < size && qualifies(position)
            if (inRun && runStart < 0) runStart = position
            if (!inRun && runStart >= 0) {
                if (longest == null || position - runStart > longest.count()) longest = runStart until position
                runStart = -1
            }
        }
        return longest
    }

    private companion object {
        const val DEFAULT_PAPER_LUMINANCE = 170
        const val DEFAULT_MINIMUM_WIDTH_SHARE = 0.3
        const val DEFAULT_MINIMUM_ROWS = 16
        const val COLUMN_PAPER_SHARE = 0.5
    }
}
