package com.example.wavefret.practice.songimport.scan

import com.example.wavefret.common.imaging.LuminanceImage
import com.example.wavefret.common.imaging.PaperPanelFinder
import com.example.wavefret.practice.TabNote

/**
 * Reads the tab shown in a video frame. Bass covers show tabs either
 * dark on white or light on a dark background, so the frame is read with
 * the writing as dark or as light: first the way that worked last time
 * (or, at the start, the way the frame's overall brightness suggests),
 * then the other way if that finds nothing.
 *
 * Many covers lay a strip of tab over the player, with staff lines drawn in
 * a pale grey; when the whole frame shows no tab, the light panel is read
 * on its own, with its faint lines counted as staff lines.
 *
 * @property scoreImageReader Reads the staffs and numbers. Type: ScoreImageReader
 * @property paperPanelFinder Finds a tab strip laid over the video. Type: PaperPanelFinder
 */
class VideoFrameTabReader(
    private val scoreImageReader: ScoreImageReader,
    private val paperPanelFinder: PaperPanelFinder = PaperPanelFinder()
) {

    private var lastWorkingInkIsLight: Boolean? = null

    /**
     * @param frame The frame's brightness. Type: LuminanceImage
     * @return The tab columns read in the frame, left to right; empty if it shows no tab. Type: List<List<TabNote>>
     */
    suspend fun read(frame: LuminanceImage): List<List<TabNote>> {
        val firstTry = lastWorkingInkIsLight ?: frame.isMostlyDark
        for (inkIsLight in listOf(firstTry, !firstTry)) {
            val columns = readWithInkDark(frame.withInkDark(inkIsLight))
            if (columns.isNotEmpty()) {
                lastWorkingInkIsLight = inkIsLight
                return columns
            }
        }
        return emptyList()
    }

    /**
     * @param frame The frame with its writing dark. Type: LuminanceImage
     * @return The tab columns read in the whole frame or, failing that, in its light panel. Type: List<List<TabNote>>
     */
    private suspend fun readWithInkDark(frame: LuminanceImage): List<List<TabNote>> {
        val wholeFrameColumns = scoreImageReader.read(frame.toBinaryImage(inkIsLight = false)).tabSystems.flatten()
        if (wholeFrameColumns.isNotEmpty()) return wholeFrameColumns
        val panel = paperPanelFinder.find(frame) ?: return emptyList()
        return scoreImageReader.read(frame.toRuledPanelBinaryImage(panel)).tabSystems.flatten()
    }
}
