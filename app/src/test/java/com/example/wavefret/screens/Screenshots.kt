package com.example.wavefret.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import java.io.File

/**
 * Saves a rendered screen to `app/build/screenshots/` for review.
 *
 * @param rootView View to render. Type: View
 * @param screenshotName File name, without extension. Type: String
 * @return Unit
 */
internal fun saveScreenshot(rootView: View, screenshotName: String) {
    val bitmap = Bitmap.createBitmap(rootView.width, rootView.height, Bitmap.Config.ARGB_8888)
    rootView.draw(Canvas(bitmap))
    val screenshotFolder = File("build/screenshots").apply { mkdirs() }
    File(screenshotFolder, "$screenshotName.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
