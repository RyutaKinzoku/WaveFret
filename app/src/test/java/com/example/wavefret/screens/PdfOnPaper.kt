package com.example.wavefret.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.OutputStream

/**
 * Stands in for Android's PDF writer, which only exists on a phone: it keeps
 * the order of calls Android insists on and writes one line for each page.
 */
@Implements(PdfDocument::class)
class PdfOnPaper {

    private val pages = mutableListOf<PdfDocument.PageInfo>()
    private var openPage: PdfDocument.Page? = null
    private var isClosed = false

    /**
     * @param pageInfo Size and number. Type: PdfDocument.PageInfo
     * @return A page to draw on. Type: PdfDocument.Page
     */
    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!isClosed && openPage == null) { "The page before is still open" }
        val canvas = Canvas(Bitmap.createBitmap(pageInfo.pageWidth, pageInfo.pageHeight, Bitmap.Config.ARGB_8888))
        val constructor = PdfDocument.Page::class.java.declaredConstructors.first { it.parameterCount == 2 }.apply { isAccessible = true }
        return (constructor.newInstance(canvas, pageInfo) as PdfDocument.Page).also {
            openPage = it
            pages += pageInfo
        }
    }

    /** @param page The page to finish. Type: PdfDocument.Page */
    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        check(page === openPage) { "Another page is open" }
        openPage = null
    }

    /** @param out Where to write. Type: OutputStream */
    @Implementation
    fun writeTo(out: OutputStream) {
        check(!isClosed && openPage == null) { "A page is still open" }
        out.write(("%PDF\n" + pages.joinToString("\n") { "page ${it.pageNumber}" }).toByteArray())
    }

    /** Nothing can be written after this. */
    @Implementation
    fun close() {
        isClosed = true
    }
}
