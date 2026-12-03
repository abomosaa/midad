package com.example.midad.ui.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class StudioExportTest {
    private val stroke = StudioStroke(listOf(StudioPoint(200f, 500f), StudioPoint(800f, 500f)), ink = 0xFF000000, width = 30f)
    @Test fun hiddenLayersAreExcludedFromActualRendering() {
        val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        try {
            val d = StudioDocument(paper = 0xFFFFFFFF, strokes = listOf(stroke))
            renderStudioDocument(Canvas(bitmap), d, 1000f, 1000f)
            assertEquals(0xFF000000.toInt(), bitmap.getPixel(500, 500))
            renderStudioDocument(Canvas(bitmap), d.copy(hiddenLayers = setOf(0)), 1000f, 1000f)
            assertEquals(0xFFFFFFFF.toInt(), bitmap.getPixel(500, 500))
        } finally { bitmap.recycle() }
    }
    @Test fun pngIs3000PixelLongEdgeAndPdfHasRealHeader() {
        val d = StudioDocument(height = 1778f, strokes = listOf(stroke))
        val png = ByteArrayOutputStream().also { exportStudio(d, it, false) }.toByteArray()
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(png, 0, png.size, options)
        assertEquals(3000, options.outHeight); assertEquals(1687, options.outWidth)
        val pdf = ByteArrayOutputStream().also { exportStudio(d, it, true) }.toByteArray()
        assertTrue(pdf.take(5).toByteArray().decodeToString().startsWith("%PDF-"))
    }
}
