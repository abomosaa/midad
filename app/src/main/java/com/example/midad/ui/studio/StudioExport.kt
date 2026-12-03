package com.example.midad.ui.studio

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream
import kotlin.math.roundToInt

internal fun exportStudio(d: StudioDocument, output: OutputStream, pdf: Boolean) {
    if (pdf) {
        val width = 900; val height = (width * d.height / d.width).roundToInt()
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
            renderStudioDocument(page.canvas, d, width.toFloat(), height.toFloat())
            document.finishPage(page); document.writeTo(output)
        } finally { document.close() }
    } else {
        val scale = 3000f / maxOf(d.width, d.height)
        val bitmap = try { Bitmap.createBitmap((d.width * scale).roundToInt(), (d.height * scale).roundToInt(), Bitmap.Config.ARGB_8888) }
        catch (error: OutOfMemoryError) { throw IllegalStateException("Not enough memory for a 3000px export", error) }
        try {
            renderStudioDocument(Canvas(bitmap), d, bitmap.width.toFloat(), bitmap.height.toFloat())
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        } finally { bitmap.recycle() }
    }
}

internal fun shareStudio(context: Context, d: StudioDocument, chooserTitle: String) {
    val directory = File(context.cacheDir, "exports").apply { mkdirs() }
    directory.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
    val file = File(directory, "midad-${System.currentTimeMillis()}.png")
    file.outputStream().use { exportStudio(d, it, false) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); clipData = ClipData.newRawUri("Midad", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
