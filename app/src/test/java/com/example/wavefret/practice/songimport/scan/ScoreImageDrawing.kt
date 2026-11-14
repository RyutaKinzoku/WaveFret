package com.example.wavefret.practice.songimport.scan

import com.example.wavefret.common.imaging.BinaryImage

/** Draws simple engraved-music shapes into a [BinaryImage] for tests. */
object ScoreImageDrawing {

    /** Draws a horizontal line [thickness] pixels thick from [left] to [right] at row [y]. */
    fun horizontalLine(image: BinaryImage, y: Int, left: Int, right: Int, thickness: Int = 2) {
        for (row in y until y + thickness) for (x in left..right) image.setInk(x, row, true)
    }

    /** Draws a vertical line from [top] to [bottom] at column [x]. */
    fun verticalLine(image: BinaryImage, x: Int, top: Int, bottom: Int, thickness: Int = 2) {
        for (column in x until x + thickness) for (y in top..bottom) image.setInk(column, y, true)
    }

    /** Draws a staff of [lineCount] lines [spacing] pixels apart, top line at [top]. Returns each line's row. */
    fun staff(image: BinaryImage, top: Int, lineCount: Int, spacing: Int, left: Int, right: Int): List<Int> {
        return List(lineCount) { index -> (top + index * spacing).also { horizontalLine(image, it, left, right) } }
    }

    /** Clears a box, as engravers do behind tab numbers. */
    fun clearBox(image: BinaryImage, left: Int, top: Int, width: Int, height: Int) {
        for (y in top until top + height) for (x in left until left + width) image.setInk(x, y, false)
    }

    /** Draws a filled ellipse, like a filled notehead, centred at ([centreX], [centreY]). */
    fun filledNotehead(image: BinaryImage, centreX: Int, centreY: Int, halfWidth: Int, halfHeight: Int) {
        for (y in centreY - halfHeight..centreY + halfHeight) for (x in centreX - halfWidth..centreX + halfWidth) {
            val dx = (x - centreX).toDouble() / halfWidth
            val dy = (y - centreY).toDouble() / halfHeight
            if (dx * dx + dy * dy <= 1.0) image.setInk(x, y, true)
        }
    }

    /** Draws a hollow ellipse, like a half or whole notehead. */
    fun hollowNotehead(image: BinaryImage, centreX: Int, centreY: Int, halfWidth: Int, halfHeight: Int) {
        for (y in centreY - halfHeight..centreY + halfHeight) for (x in centreX - halfWidth..centreX + halfWidth) {
            val dx = (x - centreX).toDouble() / halfWidth
            val dy = (y - centreY).toDouble() / halfHeight
            val distance = dx * dx + dy * dy
            if (distance <= 1.0 && distance >= 0.45) image.setInk(x, y, true)
        }
    }

    /** Draws a filled notehead with a stem rising from its right edge, [spacing] being the staff spacing. */
    fun quarterNote(image: BinaryImage, centreX: Int, centreY: Int, spacing: Int) {
        filledNotehead(image, centreX, centreY, halfWidth = spacing * 7 / 12, halfHeight = spacing * 5 / 12)
        verticalLine(image, centreX + spacing * 7 / 12 - 1, centreY - spacing * 7 / 2, centreY)
    }

    /** Draws a hollow notehead with a stem (a half note). */
    fun halfNote(image: BinaryImage, centreX: Int, centreY: Int, spacing: Int) {
        hollowNotehead(image, centreX, centreY, halfWidth = spacing * 7 / 12, halfHeight = spacing * 5 / 12)
        verticalLine(image, centreX + spacing * 7 / 12 - 1, centreY - spacing * 7 / 2, centreY)
    }

    /** Draws a hollow notehead without a stem (a whole note). */
    fun wholeNote(image: BinaryImage, centreX: Int, centreY: Int, spacing: Int) {
        hollowNotehead(image, centreX, centreY, halfWidth = spacing * 7 / 12, halfHeight = spacing * 5 / 12)
    }

    /** Draws a flat sign whose bowl sits at row [positionY]. */
    fun flat(image: BinaryImage, x: Int, positionY: Int, spacing: Int) {
        verticalLine(image, x, positionY - spacing * 9 / 4, positionY + spacing / 2)
        hollowNotehead(image, x + spacing / 3, positionY + spacing / 6, halfWidth = spacing / 3, halfHeight = spacing / 3)
    }

    /** Draws a sharp sign centred on row [positionY]. */
    fun sharp(image: BinaryImage, centreX: Int, positionY: Int, spacing: Int) {
        val halfHeight = spacing * 3 / 2
        verticalLine(image, centreX - spacing / 4, positionY - halfHeight, positionY + halfHeight)
        verticalLine(image, centreX + spacing / 4, positionY - halfHeight, positionY + halfHeight)
        horizontalLine(image, positionY - spacing / 3, centreX - spacing / 2, centreX + spacing / 2)
        horizontalLine(image, positionY + spacing / 3, centreX - spacing / 2, centreX + spacing / 2)
    }

    /** Draws a simplified treble clef starting at column [x]: a stroke from above the staff to below it through a loop on the G line. */
    fun trebleClef(image: BinaryImage, x: Int, staffTop: Int, spacing: Int) {
        verticalLine(image, x + spacing, staffTop - spacing * 3 / 2, staffTop + spacing * 4 + spacing * 3 / 2, thickness = 3)
        hollowNotehead(image, x + spacing, staffTop + spacing * 3, halfWidth = spacing, halfHeight = spacing)
    }

    /** Draws a simplified bass clef starting at column [x]: a curl around the F line and a stroke ending inside the staff, with two dots. */
    fun bassClef(image: BinaryImage, x: Int, staffTop: Int, spacing: Int) {
        hollowNotehead(image, x + spacing, staffTop + spacing, halfWidth = spacing, halfHeight = spacing)
        verticalLine(image, x + spacing * 2 - 1, staffTop + spacing, staffTop + spacing * 5 / 2, thickness = 3)
        filledNotehead(image, x + spacing * 3, staffTop + spacing / 2, halfWidth = 2, halfHeight = 2)
        filledNotehead(image, x + spacing * 3, staffTop + spacing * 3 / 2, halfWidth = 2, halfHeight = 2)
    }

    /** Fills a rectangle from ([left], [top]) to ([right], [bottom]), edges included. */
    fun filledRectangle(image: BinaryImage, left: Int, top: Int, right: Int, bottom: Int) {
        for (y in top..bottom) for (x in left..right) image.setInk(x, y, true)
    }

    /** Draws a sharp as a low-resolution scan shows it: a solid block with its four ends sticking out, centred on row [positionY]. */
    fun blurredSharp(image: BinaryImage, centreX: Int, positionY: Int, spacing: Int) {
        filledRectangle(image, centreX - spacing * 9 / 20, positionY - spacing * 7 / 10, centreX + spacing * 9 / 20, positionY + spacing * 7 / 10)
        verticalLine(image, centreX - spacing * 3 / 10, positionY - spacing * 7 / 5, positionY + spacing * 7 / 5)
        verticalLine(image, centreX + spacing * 3 / 10, positionY - spacing * 7 / 5, positionY + spacing * 7 / 5)
    }

    /**
     * Draws a time signature as a low-resolution scan shows it: both digits
     * merged into one outline almost two spacings wide and as tall as the
     * staff whose top line is at [staffTop], with a notehead-sized closed
     * loop (like the triangle of a 4) inside its upper half.
     */
    fun mergedTimeSignature(image: BinaryImage, left: Int, staffTop: Int, spacing: Int) {
        val right = left + spacing * 23 / 12
        val bottom = staffTop + spacing * 4
        verticalLine(image, left, staffTop + 1, bottom, thickness = 3)
        verticalLine(image, right - 2, staffTop + 1, bottom, thickness = 3)
        horizontalLine(image, staffTop + 1, left, right, thickness = 3)
        horizontalLine(image, staffTop + spacing * 2, left, right, thickness = 3)
        horizontalLine(image, bottom - 2, left, right, thickness = 3)
        hollowNotehead(image, (left + right) / 2, staffTop + spacing, halfWidth = spacing * 7 / 12, halfHeight = spacing * 5 / 12)
    }

    /** Draws a time signature as two solid digit-sized blocks, one in each half of the staff whose top line is at [staffTop]. */
    fun timeSignature(image: BinaryImage, left: Int, staffTop: Int, spacing: Int) {
        filledRectangle(image, left, staffTop + 1, left + spacing, staffTop + spacing * 2 - 2)
        filledRectangle(image, left, staffTop + spacing * 2 + 2, left + spacing, staffTop + spacing * 4)
    }
}
