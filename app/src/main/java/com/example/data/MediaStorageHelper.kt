package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaStorageHelper(private val context: Context) {

    private val blueprintsDir: File
        get() = File(context.filesDir, "blueprints").apply { mkdirs() }

    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { mkdirs() }

    fun createCameraTempFile(): File {
        val camDir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(camDir, "capture_${System.currentTimeMillis()}.jpg")
    }

    fun getDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "denah_import"
    }

    fun isPdfUri(uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri)
        if (mime == "application/pdf") return true
        val name = getDisplayName(uri).lowercase()
        return name.endsWith(".pdf")
    }

    suspend fun getPdfPageCount(uri: Uri): Int = withContext(Dispatchers.IO) {
        val tempPdf = copyUriToTempPdf(uri) ?: return@withContext 0
        try {
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Exception) {
            0
        } finally {
            tempPdf.delete()
        }
    }

    suspend fun renderPdfPageToBlueprintFile(uri: Uri, pageIndex: Int): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            val fileName = getDisplayName(uri)
            val tempPdf = copyUriToTempPdf(uri) ?: return@withContext null
            try {
                ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@withContext null
                        val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val maxDim = 2200f
                            val scale = minOf(maxDim / maxOf(page.width, 1), maxDim / maxOf(page.height, 1)).coerceIn(1.0f, 3.0f)
                            val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                            val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            val c = Canvas(bmp)
                            c.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outFile = File(blueprintsDir, "bp_${UUID.randomUUID()}.png")
                            FileOutputStream(outFile).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                            }
                            bmp.recycle()
                            val label = if (renderer.pageCount > 1) {
                                "$fileName (Hal. ${safeIdx + 1}/${renderer.pageCount})"
                            } else {
                                fileName
                            }
                            outFile.absolutePath to label
                        }
                    }
                }
            } catch (_: Exception) {
                null
            } finally {
                tempPdf.delete()
            }
        }

    suspend fun saveBlueprintImageFromUri(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        val fileName = getDisplayName(uri)
        val bmp = decodeSampledBitmap(uri, 2200) ?: return@withContext null
        val outFile = File(blueprintsDir, "bp_${UUID.randomUUID()}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 94, fos)
        }
        bmp.recycle()
        outFile.absolutePath to fileName
    }

    suspend fun savePhotoFromUri(uri: Uri): PhotoEvidence? = withContext(Dispatchers.IO) {
        val bmp = decodeSampledBitmap(uri, 1400) ?: return@withContext null
        saveBitmapAsPhoto(bmp)
    }

    suspend fun savePhotoFromFile(file: File): PhotoEvidence? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val bmp = decodeSampledBitmapFromFile(file.absolutePath, 1400) ?: return@withContext null
        val result = saveBitmapAsPhoto(bmp)
        file.delete()
        result
    }

    private fun saveBitmapAsPhoto(bmp: Bitmap): PhotoEvidence {
        val ratio = bmp.width.toFloat() / maxOf(bmp.height, 1).toFloat()
        val outFile = File(photosDir, "ph_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
        }
        bmp.recycle()
        return PhotoEvidence(
            id = "ph-${UUID.randomUUID().toString().take(8)}",
            filePath = outFile.absolutePath,
            aspectRatio = ratio,
            caption = "",
            timestamp = currentTimeStamp()
        )
    }

    suspend fun generateDefaultSampleBlueprint(): String = withContext(Dispatchers.IO) {
        val outFile = File(blueprintsDir, "sample_jkt04_dh1.png")
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile.absolutePath

        val w = 1600
        val h = 1100
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            strokeWidth = 1.5f
            style = Paint.Style.STROKE
        }
        for (x in 80 until 1520 step 80) c.drawLine(x.toFloat(), 80f, x.toFloat(), 1020f, gridPaint)
        for (y in 80 until 1020 step 80) c.drawLine(80f, y.toFloat(), 1520f, y.toFloat(), gridPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            strokeWidth = 6f
            style = Paint.Style.STROKE
        }
        c.drawRect(80f, 80f, 1520f, 1020f, borderPaint)

        // MMR-01 Room
        val fillLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() }
        val roomStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF334155.toInt()
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        c.drawRect(110f, 110f, 370f, 290f, fillLight)
        c.drawRect(110f, 110f, 370f, 290f, roomStroke)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("MMR-01 (FIBER ENTRY)", 126f, 200f, titlePaint)

        val podTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rackFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF1F5F9.toInt() }
        val rackStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val podStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF475569.toInt()
            strokeWidth = 2.6f
            style = Paint.Style.STROKE
        }

        val pods = listOf(
            Triple("SERVER POD A", 140f, 360f),
            Triple("SERVER POD B", 140f, 680f),
            Triple("SERVER POD C", 860f, 360f),
            Triple("SERVER POD D", 860f, 680f)
        )
        pods.forEach { (name, px, py) ->
            c.drawRect(px, py, px + 580f, py + 230f, podStroke)
            c.drawText(name, px + 20f, py + 34f, podTitlePaint)
            for (r in 0 until 10) {
                val rx = px + 24f + r * 54f
                val ry = py + 55f
                c.drawRect(rx, ry, rx + 42f, ry + 145f, rackFill)
                c.drawRect(rx, ry, rx + 42f, ry + 145f, rackStroke)
            }
        }

        // Overhead trunking corridor dashed guides
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            strokeWidth = 2.4f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        c.drawRect(RectF(110f, 325f, 1470f, 347f), dashPaint)
        c.drawRect(RectF(110f, 625f, 1470f, 647f), dashPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF334155.toInt()
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("MAIN OVERHEAD FIBER TRUNKING CORRIDOR A-B", 540f, 342f, labelPaint)
        c.drawText("MAIN OVERHEAD FIBER TRUNKING CORRIDOR C-D", 540f, 642f, labelPaint)

        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()
        outFile.absolutePath
    }

    private fun copyUriToTempPdf(uri: Uri): File? {
        return runCatching {
            val temp = File(context.cacheDir, "tmp_import_${System.currentTimeMillis()}.pdf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            } ?: return null
            temp
        }.getOrNull()
    }

    fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            scaleDownIfNeeded(raw, maxDim)
        }.getOrNull()
    }

    fun decodeSampledBitmapFromFile(path: String, maxDim: Int = 2048): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            scaleDownIfNeeded(raw, maxDim)
        }.getOrNull()
    }

    private fun calculateInSampleSize(w: Int, h: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(w, h)
        while (largest / inSampleSize > maxDim * 1.5f) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val maxCur = maxOf(bmp.width, bmp.height)
        if (maxCur <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxCur.toFloat()
        val newW = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bmp.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bmp, newW, newH, true)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }
}
