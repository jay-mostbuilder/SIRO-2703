package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.ActivityStatuses
import com.example.data.AttendanceStatuses
import com.example.data.DailyReport
import com.example.data.ExportFormat
import com.example.data.ExportOrientation
import com.example.data.ExportPaperSize
import com.example.data.IssueItem
import com.example.data.IssueStatuses
import com.example.data.MediaStorageHelper
import com.example.data.Project
import com.example.data.ReportStatuses
import com.example.data.SubkonActivity
import com.example.data.SubkonAttendance
import com.example.data.TrunkingMarking
import com.example.data.issueStatusColorInt
import com.example.data.parseHexColor
import com.example.firebase.MaterialLogDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ReportExportEngine(
    private val context: Context,
    private val media: MediaStorageHelper
) {

    suspend fun buildReportSheetBitmaps(
        project: Project,
        report: DailyReport,
        projectIssues: List<IssueItem>,
        paperSize: ExportPaperSize,
        orientationMode: ExportOrientation
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val pages = mutableListOf<Bitmap>()
        val defaultSheetId = project.defaultSheetId

        var pageW = if (paperSize == ExportPaperSize.A3) 2480 else 1754
        var pageH = if (paperSize == ExportPaperSize.A3) 1754 else 1240
        var margin = (pageW * 0.022f).roundToInt()
        var contentW = pageW - margin * 2
        var scaleFactor = pageW / 1754f
        var paperIsLandscape = true

        // 1. Unified layout sheet per project drawing sheet (matching HTML prototype)
        for ((sIdx, sheet) in project.sheets.withIndex()) {
            val bpBmp = if (sheet.blueprintPath.isNotBlank()) {
                media.decodeSampledBitmapFromFile(sheet.blueprintPath, 1900)
            } else null
            val sheetMarkings = report.markingsForSheet(sheet.id, defaultSheetId)
            val sheetIssues = projectIssues.filter { (it.sheetId.ifBlank { defaultSheetId }) == sheet.id }

            if (sIdx > 0 && bpBmp == null && sheetMarkings.isEmpty() && sheetIssues.isEmpty()) {
                continue
            }

            val spec = resolveLayoutSpec(paperSize, orientationMode, bpBmp?.width ?: 1600, bpBmp?.height ?: 1100)
            pageW = spec.width
            pageH = spec.height
            paperIsLandscape = spec.isLandscape
            margin = (pageW * 0.022f).roundToInt()
            contentW = pageW - margin * 2
            scaleFactor = pageW / 1754f

            val sheetBitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
            val c1 = Canvas(sheetBitmap)
            c1.drawColor(Color.WHITE)

            var curY = margin.toFloat()
            val headerH = 60f * scaleFactor
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Header Banner
            paint.color = 0xFF0F172A.toInt()
            c1.drawRect(margin.toFloat(), curY, (margin + contentW).toFloat(), curY + headerH, paint)

            val sheetTag = if (project.sheets.size > 1) " [${sheet.name}]" else ""
            val hTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16.5f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            c1.drawText(
                "SIRO-2703 — DAILY ICT TRUNKING PROGRESS & ISSUE REPORT$sheetTag",
                margin + 14f * scaleFactor,
                curY + 25f * scaleFactor,
                hTitlePaint
            )

            val vendorSuffix = if (report.vendor.isNotBlank()) "  |  Vendor: ${report.vendor}" else ""
            val workerSuffix = if (report.workerCount.isNotBlank()) " (${report.workerCount} Pekerja)" else ""
            val hSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFCBD5E1.toInt()
                textSize = 9.5f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            c1.drawText(
                "Project: ${project.name}  |  Zone: ${report.zone}  |  Date: ${report.date}  |  Status: ${report.status.uppercase()}$vendorSuffix$workerSuffix  |  Issues: ${sheetIssues.size}",
                margin + 14f * scaleFactor,
                curY + 46f * scaleFactor,
                hSubPaint
            )
            curY += headerH + 9f * scaleFactor

            val hasOptionalIssue = report.issuesNote.isNotBlank()
            val footerH = (if (hasOptionalIssue) 152f else 128f) * scaleFactor
            val mapAreaH = pageH - curY - footerH - margin

            // Compose blueprint + markings + pins into source canvas
            val compW = bpBmp?.width ?: 1600
            val compH = bpBmp?.height ?: 1100
            val compBmp = Bitmap.createBitmap(compW, compH, Bitmap.Config.ARGB_8888)
            val compCanvas = Canvas(compBmp)
            if (bpBmp != null) {
                compCanvas.drawBitmap(bpBmp, 0f, 0f, null)
            } else {
                compCanvas.drawColor(0xFFF8FAFC.toInt())
                val emptyText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF64748B.toInt()
                    textSize = 28f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                compCanvas.drawText("Denah ${sheet.name} belum diunggah", compW / 2f, compH / 2f, emptyText)
            }

            sheetMarkings.forEach { drawMarking(compCanvas, it, project) }
            sheetIssues.forEach { iss ->
                if (iss.marker != null) drawIssuePin(compCanvas, iss)
            }

            drawFittedBitmap(
                c1,
                compBmp,
                RectF(margin.toFloat(), curY, (margin + contentW).toFloat(), curY + mapAreaH),
                spec.rotateDrawing90
            )
            compBmp.recycle()
            bpBmp?.recycle()

            // Footer panel
            val footY = curY + mapAreaH + 8f * scaleFactor
            paint.color = 0xFFF8FAFC.toInt()
            c1.drawRect(margin.toFloat(), footY, (margin + contentW).toFloat(), footY + footerH, paint)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFCBD5E1.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1.4f * scaleFactor
            }
            c1.drawRect(margin.toFloat(), footY, (margin + contentW).toFloat(), footY + footerH, borderPaint)

            // Legend row
            var legX = margin + 12f * scaleFactor
            val legY = footY + 19f * scaleFactor
            val legTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 9.2f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            project.statuses.forEach { st ->
                val count = sheetMarkings.count { it.statusId == st.id }
                paint.color = parseHexColor(st.colorHex).toInt()
                c1.drawRect(legX, legY - 8.5f * scaleFactor, legX + 14f * scaleFactor, legY + 0.5f * scaleFactor, paint)
                val label = "${st.label.replace(" completed", "")} ($count)"
                c1.drawText(label, legX + 18f * scaleFactor, legY, legTextPaint)
                legX += 18f * scaleFactor + legTextPaint.measureText(label) + 14f * scaleFactor
            }
            if (sheetIssues.isNotEmpty()) {
                paint.color = 0xFFE11D48.toInt()
                c1.drawCircle(legX + 6f * scaleFactor, legY - 4f * scaleFactor, 5f * scaleFactor, paint)
                legTextPaint.color = 0xFFBE123C.toInt()
                c1.drawText("Issue Pin (${sheetIssues.size})", legX + 14f * scaleFactor, legY, legTextPaint)
                legTextPaint.color = 0xFF0F172A.toInt()
            }

            // Left details & Right signature boxes
            val sigColW = contentW * 0.32f
            val leftColW = contentW - sigColW - 22f * scaleFactor
            val bodyBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 9.2f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyNorm = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E293B.toInt()
                textSize = 9.2f * scaleFactor
            }
            val lineH = 12.2f * scaleFactor
            var textY = legY + 18f * scaleFactor
            val valueX = margin + 104f * scaleFactor

            c1.drawText("Pekerjaan Hari Ini:", margin + 12f * scaleFactor, textY, bodyBold)
            val actText = if (report.activities.isNotEmpty()) report.activities.joinToString(", ") else "-"
            textY = drawWrappedText(c1, actText, valueX, textY, leftColW - 92f * scaleFactor, lineH, 2, bodyNorm)

            textY += 3f * scaleFactor
            c1.drawText("Catatan:", margin + 12f * scaleFactor, textY, bodyBold)
            textY = drawWrappedText(c1, report.notes.ifBlank { "-" }, valueX, textY, leftColW - 92f * scaleFactor, lineH, 2, bodyNorm)

            if (hasOptionalIssue) {
                textY += 3f * scaleFactor
                c1.drawText("Kendala / Issue:", margin + 12f * scaleFactor, textY, bodyBold)
                drawWrappedText(c1, report.issuesNote, valueX, textY, leftColW - 92f * scaleFactor, lineH, 2, bodyNorm)
            }

            val sigX = margin + contentW - sigColW - 10f * scaleFactor
            val sigY = legY + 10f * scaleFactor
            val sigH = footerH - 38f * scaleFactor
            val halfSigW = (sigColW - 8f * scaleFactor) / 2f

            val sigBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF94A3B8.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1.2f * scaleFactor
            }
            c1.drawRect(sigX, sigY, sigX + halfSigW, sigY + sigH, sigBorder)
            c1.drawRect(sigX + halfSigW + 8f * scaleFactor, sigY, sigX + sigColW, sigY + sigH, sigBorder)

            val sigLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF475569.toInt()
                textSize = 8f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            c1.drawText("Prepared By:", sigX + 6f * scaleFactor, sigY + 12f * scaleFactor, sigLabelPaint)
            c1.drawText("Approved By:", sigX + halfSigW + 14f * scaleFactor, sigY + 12f * scaleFactor, sigLabelPaint)

            val approvalEntry = report.auditLog.firstOrNull { it.action.startsWith("Approved") }
            val sigValPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 8.6f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            c1.drawText(
                report.vendor.ifBlank { "Field Engineer" }.take(22),
                sigX + 6f * scaleFactor,
                sigY + sigH - 14f * scaleFactor,
                sigValPaint
            )
            c1.drawText(
                if (report.status == ReportStatuses.APPROVED) "APPROVED (${approvalEntry?.time ?: report.date})" else "Pending Review",
                sigX + halfSigW + 14f * scaleFactor,
                sigY + sigH - 14f * scaleFactor,
                sigValPaint
            )

            pages.add(sheetBitmap)
        }

        // 2. Integrated Issue & Resolution Log pages (2-column compact cards)
        if (projectIssues.isNotEmpty()) {
            val colGap = 12f * scaleFactor
            val colW = (contentW - colGap) / 2f
            val colHeights = FloatArray(2)
            var issCanvas: Canvas? = null
            var issPageBmp: Bitmap? = null

            fun startIssuePage(isCont: Boolean) {
                issPageBmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                issCanvas = Canvas(issPageBmp!!).apply { drawColor(Color.WHITE) }
                val barH = 46f * scaleFactor
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFBE123C.toInt() }
                issCanvas!!.drawRect(margin.toFloat(), margin.toFloat(), (margin + contentW).toFloat(), margin + barH, barPaint)

                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 14f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                issCanvas!!.drawText(
                    "ISSUE & RESOLUTION LOG${if (isCont) " (LANJUTAN)" else ""} — ${project.name.uppercase()}",
                    margin + 12f * scaleFactor,
                    margin + 21f * scaleFactor,
                    tPaint
                )
                val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFFE4E6.toInt()
                    textSize = 8.6f * scaleFactor
                }
                val openCount = projectIssues.count { it.status == IssueStatuses.OPEN }
                val progCount = projectIssues.count { it.status == IssueStatuses.IN_PROGRESS }
                val resCount = projectIssues.count { it.status == IssueStatuses.RESOLVED || it.status == IssueStatuses.CLOSED }
                issCanvas!!.drawText(
                    "Area: ${report.zone}  |  Date: ${report.date}  |  Total: ${projectIssues.size}  |  Open: $openCount  |  Progress: $progCount  |  Resolved/Closed: $resCount",
                    margin + 12f * scaleFactor,
                    margin + 37f * scaleFactor,
                    sPaint
                )
                val startY = margin + barH + 10f * scaleFactor
                colHeights[0] = startY
                colHeights[1] = startY
                pages.add(issPageBmp!!)
            }

            startIssuePage(false)

            for (iss in projectIssues) {
                val hasPhotos = iss.photos.isNotEmpty()
                val cardH = (if (hasPhotos) 240f else 132f) * scaleFactor
                var targetCol = if (colHeights[0] <= colHeights[1]) 0 else 1
                if (colHeights[targetCol] + cardH > pageH - margin) {
                    val other = 1 - targetCol
                    if (colHeights[other] + cardH <= pageH - margin) {
                        targetCol = other
                    } else {
                        startIssuePage(true)
                        targetCol = 0
                    }
                }
                val c = issCanvas!!
                val cardX = margin + targetCol * (colW + colGap)
                val cardY = colHeights[targetCol]

                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                val brdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * scaleFactor
                }
                c.drawRect(cardX, cardY, cardX + colW, cardY + cardH, bgPaint)
                c.drawRect(cardX, cardY, cardX + colW, cardY + cardH, brdPaint)

                val topH = 32f * scaleFactor
                bgPaint.color = 0xFFF1F5F9.toInt()
                c.drawRect(cardX, cardY, cardX + colW, cardY + topH, bgPaint)
                c.drawRect(cardX, cardY, cardX + colW, cardY + topH, brdPaint)

                bgPaint.color = issueStatusColorInt(iss.status)
                c.drawRect(cardX, cardY, cardX + 6f * scaleFactor, cardY + cardH, bgPaint)

                val textX = cardX + 12f * scaleFactor
                val textMaxW = colW - 20f * scaleFactor
                val issSheet = project.sheets.firstOrNull { it.id == iss.sheetId } ?: project.sheets.first()
                val sheetPrefix = if (project.sheets.size > 1) "[${issSheet.name}] " else ""

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 9.5f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(ellipsize("${iss.code} — ${iss.title}", titlePaint, textMaxW), textX, cardY + 14f * scaleFactor, titlePaint)

                val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF475569.toInt()
                    textSize = 7.6f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(
                    ellipsize("[${iss.status.uppercase()} | ${iss.severity}] • $sheetPrefix${iss.area} • ${iss.date}", metaPaint, textMaxW),
                    textX,
                    cardY + 26f * scaleFactor,
                    metaPaint
                )

                val labelP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 8.4f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val valP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF1E293B.toInt()
                    textSize = 8.4f * scaleFactor
                }
                var bodyY = cardY + topH + 13f * scaleFactor
                val lOff = 52f * scaleFactor
                c.drawText("Deskripsi:", textX, bodyY, labelP)
                bodyY = drawWrappedText(c, iss.description.ifBlank { "-" }, textX + lOff, bodyY, textMaxW - lOff, 10.6f * scaleFactor, 3, valP)

                bodyY += 2f * scaleFactor
                labelP.color = 0xFF065F46.toInt()
                c.drawText("Solusi:", textX, bodyY, labelP)
                drawWrappedText(c, iss.solution.ifBlank { "-" }, textX + lOff, bodyY, textMaxW - lOff, 10.6f * scaleFactor, 2, valP)

                if (hasPhotos) {
                    val mediaY = cardY + 104f * scaleFactor
                    val mediaH = cardH - 114f * scaleFactor
                    val maxItems = min(iss.photos.size, 3)
                    val slotGap = 8f * scaleFactor
                    val slotW = (textMaxW - (maxItems - 1) * slotGap) / maxItems
                    var mX = textX
                    val capP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF334155.toInt()
                        textSize = 7f * scaleFactor
                    }
                    for (pIdx in 0 until maxItems) {
                        val ph = iss.photos[pIdx]
                        val pBmp = media.decodeSampledBitmapFromFile(ph.filePath, 600)
                        if (pBmp != null) {
                            val capRes = 13f * scaleFactor
                            val availH = mediaH - capRes
                            val sc = min(slotW / max(pBmp.width, 1), availH / max(pBmp.height, 1))
                            val dW = pBmp.width * sc
                            val dH = pBmp.height * sc
                            val dX = mX + (slotW - dW) / 2f
                            val dY = mediaY + (availH - dH) / 2f
                            c.drawBitmap(pBmp, null, RectF(dX, dY, dX + dW, dY + dH), null)
                            c.drawRect(dX, dY, dX + dW, dY + dH, brdPaint)
                            c.drawText(
                                (ph.caption.ifBlank { "Bukti ${iss.code} #${pIdx + 1}" }).take(26),
                                dX,
                                dY + dH + 9.5f * scaleFactor,
                                capP
                            )
                            pBmp.recycle()
                        }
                        mX += slotW + slotGap
                    }
                }

                colHeights[targetCol] += cardH + 9f * scaleFactor
            }
        }

        // 3. Site Photographic Documentation pages (max 9 photos/page)
        val maxPerPage = 9
        if (report.photos.isNotEmpty()) {
            val totalPhotoPages = ceil(report.photos.size / maxPerPage.toFloat()).toInt()
            for (pIdx in 0 until totalPhotoPages) {
                val slice = report.photos.subList(
                    pIdx * maxPerPage,
                    min((pIdx + 1) * maxPerPage, report.photos.size)
                )
                val count = slice.size
                val cols: Int
                val rows: Int
                when {
                    count == 1 -> { cols = 1; rows = 1 }
                    count == 2 -> {
                        cols = if (paperIsLandscape) 2 else 1
                        rows = if (paperIsLandscape) 1 else 2
                    }
                    count <= 4 -> { cols = 2; rows = 2 }
                    count <= 6 -> {
                        cols = if (paperIsLandscape) 3 else 2
                        rows = if (paperIsLandscape) 2 else 3
                    }
                    else -> { cols = 3; rows = 3 }
                }

                val pBmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                val cp = Canvas(pBmp)
                cp.drawColor(Color.WHITE)

                val pHdrH = 50f * scaleFactor
                val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
                cp.drawRect(margin.toFloat(), margin.toFloat(), (margin + contentW).toFloat(), margin + pHdrH, pPaint)

                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 15f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                cp.drawText(
                    "SITE PHOTOGRAPHIC DOCUMENTATION — ${project.name.uppercase()}",
                    margin + 14f * scaleFactor,
                    margin + 22f * scaleFactor,
                    tPaint
                )
                val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    textSize = 9f * scaleFactor
                }
                cp.drawText(
                    "Area: ${report.zone}  |  Date: ${report.date}  |  Lembar Foto ${pIdx + 1}/$totalPhotoPages",
                    margin + 14f * scaleFactor,
                    margin + 39f * scaleFactor,
                    sPaint
                )

                val topY = margin + pHdrH + 12f * scaleFactor
                val availH = pageH - topY - margin
                val gap = 12f * scaleFactor
                val cellW = (contentW - gap * (cols - 1)) / cols
                val cellH = (availH - gap * (rows - 1)) / rows
                val capStrip = 24f * scaleFactor

                val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8FAFC.toInt() }
                val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * scaleFactor
                }
                val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 8.4f * scaleFactor
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }

                for (j in slice.indices) {
                    val ph = slice[j]
                    val col = j % cols
                    val row = floor(j / cols.toFloat()).toInt()
                    val x = margin + col * (cellW + gap)
                    val y = topY + row * (cellH + gap)
                    val img = media.decodeSampledBitmapFromFile(ph.filePath, 900) ?: continue

                    val maxImgW = cellW - 12f * scaleFactor
                    val maxImgH = cellH - capStrip - 10f * scaleFactor
                    val sc = min(maxImgW / max(img.width, 1), maxImgH / max(img.height, 1))
                    val dW = img.width * sc
                    val dH = img.height * sc
                    val totalCardH = dH + capStrip
                    val cardX = x + (cellW - dW) / 2f
                    val cardY = y + (cellH - totalCardH) / 2f

                    cp.drawRect(cardX, cardY, cardX + dW, cardY + totalCardH, cardFill)
                    cp.drawRect(cardX, cardY, cardX + dW, cardY + totalCardH, cardStroke)
                    cp.drawBitmap(img, null, RectF(cardX, cardY, cardX + dW, cardY + dH), null)

                    val gIdx = pIdx * maxPerPage + j + 1
                    val cap = "#$gIdx (${ph.timestamp}) — ${ph.caption.ifBlank { "Installation evidence" }}"
                    cp.drawText(ellipsize(cap, capPaint, dW - 14f * scaleFactor), cardX + 7f * scaleFactor, cardY + dH + 15.5f * scaleFactor, capPaint)
                    img.recycle()
                }
                pages.add(pBmp)
            }
        }

        pages
    }

    suspend fun exportAndShare(
        project: Project,
        report: DailyReport,
        issues: List<IssueItem>,
        paperSize: ExportPaperSize,
        orientation: ExportOrientation,
        format: ExportFormat
    ): String = withContext(Dispatchers.IO) {
        val bitmaps = buildReportSheetBitmaps(project, report, issues, paperSize, orientation)
        if (bitmaps.isEmpty()) return@withContext "Tidak ada halaman untuk diekspor"

        val safeProj = project.name.replace(Regex("[^A-Za-z0-9_-]+"), "_")
        val baseName = "SIRO-2703_${safeProj}_${report.date}"
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }

        try {
            val savedFile: File
            val mimeType: String
            when (format) {
                ExportFormat.PDF -> {
                    val pdf = PdfDocument()
                    bitmaps.forEachIndexed { idx, bmp ->
                        val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                        val page = pdf.startPage(pageInfo)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        pdf.finishPage(page)
                    }
                    savedFile = File(exportDir, "$baseName.pdf")
                    FileOutputStream(savedFile).use { fos -> pdf.writeTo(fos) }
                    pdf.close()
                    mimeType = "application/pdf"
                    saveToDownloadsMediaStore(savedFile, "$baseName.pdf", mimeType)
                }
                ExportFormat.PNG, ExportFormat.JPG -> {
                    val ext = if (format == ExportFormat.PNG) "png" else "jpg"
                    mimeType = if (format == ExportFormat.PNG) "image/png" else "image/jpeg"
                    val compFmt = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    var firstFile: File? = null
                    bitmaps.forEachIndexed { idx, bmp ->
                        val fName = if (bitmaps.size > 1) "${baseName}_page${idx + 1}.$ext" else "$baseName.$ext"
                        val outFile = File(exportDir, fName)
                        FileOutputStream(outFile).use { fos -> bmp.compress(compFmt, 92, fos) }
                        saveToDownloadsMediaStore(outFile, fName, mimeType)
                        if (firstFile == null) firstFile = outFile
                    }
                    savedFile = firstFile!!
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    savedFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, baseName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Bagikan / Simpan Laporan")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(chooser) }
            }

            "${format.name} Report terpadu tersimpan (${bitmaps.size} halaman)"
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun printReport(
        project: Project,
        report: DailyReport,
        issues: List<IssueItem>,
        paperSize: ExportPaperSize,
        orientation: ExportOrientation
    ) {
        val bitmaps = buildReportSheetBitmaps(project, report, issues, paperSize, orientation)
        if (bitmaps.isEmpty()) return

        withContext(Dispatchers.Main) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return@withContext
            val jobName = "SIRO-2703_${project.name}_${report.date}"
            val firstLandscape = bitmaps.first().width >= bitmaps.first().height
            val mediaSize = when {
                paperSize == ExportPaperSize.A3 && firstLandscape -> PrintAttributes.MediaSize.ISO_A3.asLandscape()
                paperSize == ExportPaperSize.A3 -> PrintAttributes.MediaSize.ISO_A3.asPortrait()
                firstLandscape -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                else -> PrintAttributes.MediaSize.ISO_A4.asPortrait()
            }
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()

            printManager.print(jobName, object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(bitmaps.size)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val pdf = PdfDocument()
                    try {
                        bitmaps.forEachIndexed { idx, bmp ->
                            if (cancellationSignal?.isCanceled == true) {
                                pdf.close()
                                callback.onWriteCancelled()
                                return
                            }
                            val pInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                            val p = pdf.startPage(pInfo)
                            p.canvas.drawBitmap(bmp, 0f, 0f, null)
                            pdf.finishPage(p)
                        }
                        FileOutputStream(destination.fileDescriptor).use { fos ->
                            pdf.writeTo(fos)
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        pdf.close()
                    }
                }

                override fun onFinish() {
                    bitmaps.forEach { if (!it.isRecycled) it.recycle() }
                }
            }, attrs)
        }
    }

    // =========================================================================
    // SUBCONTRACTOR ATTENDANCE & ACTIVITY REPORT EXPORT / PRINT
    // =========================================================================
    suspend fun buildSubkonReportBitmaps(
        project: Project,
        date: String,
        attendances: List<SubkonAttendance>,
        activities: List<SubkonActivity>,
        paperSize: ExportPaperSize,
        materials: List<MaterialLogDoc> = emptyList()
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val pages = mutableListOf<Bitmap>()
        val pageW = if (paperSize == ExportPaperSize.A3) 2480 else 1754
        val pageH = if (paperSize == ExportPaperSize.A3) 1754 else 1240
        val margin = (pageW * 0.022f).roundToInt()
        val contentW = pageW - margin * 2
        val sc = pageW / 1754f

        val bgFill = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * sc
        }

        // ---- SECTION 1: Attendance Table Pages ----
        if (attendances.isNotEmpty() || activities.isEmpty()) {
            val total = attendances.size
            val hadir = attendances.count { it.status == AttendanceStatuses.PRESENT }
            val lembur = attendances.count { it.status == AttendanceStatuses.OVERTIME }
            val izinSakit = attendances.count { it.status == AttendanceStatuses.PERMIT || it.status == AttendanceStatuses.SICK }
            val alpha = attendances.count { it.status == AttendanceStatuses.ABSENT }
            val apdOk = attendances.count { it.apdChecked }

            val colWeights = floatArrayOf(0.04f, 0.16f, 0.16f, 0.12f, 0.14f, 0.07f, 0.07f, 0.05f, 0.08f, 0.11f)
            val colHeaders = listOf("No", "Nama Pekerja", "Vendor / Subkon", "Role", "Project / Zona Kerja", "Masuk", "Pulang", "APD", "Status", "Catatan")
            val rowH = 34f * sc
            val tblHdrH = 30f * sc

            fun startAttendancePage(isCont: Boolean): Canvas {
                val bmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(Color.WHITE)

                val hdrH = 58f * sc
                bgFill.color = 0xFF0F172A.toInt()
                c.drawRect(margin.toFloat(), margin.toFloat(), (margin + contentW).toFloat(), margin + hdrH, bgFill)

                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 15.5f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(
                    "SIRO-2703 — ABSEN KEHADIRAN SUBKONTRAKTOR${if (isCont) " (LANJUTAN)" else ""}",
                    margin + 14f * sc,
                    margin + 24f * sc,
                    tPaint
                )
                val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    textSize = 9.2f * sc
                }
                c.drawText(
                    "Project: ${project.name}  |  Date: $date  |  Total: $total  |  Hadir: $hadir  |  Lembur: $lembur  |  Izin/Sakit: $izinSakit  |  Alpha: $alpha  |  APD Lengkap: $apdOk/$total",
                    margin + 14f * sc,
                    margin + 44f * sc,
                    sPaint
                )

                // KPI Strip
                var kpiY = margin + hdrH + 10f * sc
                val kpiH = 42f * sc
                val kpiItems = listOf(
                    Triple("TOTAL PEKERJA", "$total", 0xFF0F172A.toInt()),
                    Triple("HADIR", "$hadir", 0xFF059669.toInt()),
                    Triple("LEMBUR", "$lembur", 0xFF0284C7.toInt()),
                    Triple("IZIN / SAKIT", "$izinSakit", 0xFFD97706.toInt()),
                    Triple("ALPHA", "$alpha", 0xFFE11D48.toInt())
                )
                val kpiGap = 10f * sc
                val kpiW = (contentW - kpiGap * (kpiItems.size - 1)) / kpiItems.size
                kpiItems.forEachIndexed { idx, (label, value, color) ->
                    val x = margin + idx * (kpiW + kpiGap)
                    bgFill.color = 0xFFF8FAFC.toInt()
                    c.drawRect(x, kpiY, x + kpiW, kpiY + kpiH, bgFill)
                    c.drawRect(x, kpiY, x + kpiW, kpiY + kpiH, borderStroke)
                    bgFill.color = color
                    c.drawRect(x, kpiY, x + 5f * sc, kpiY + kpiH, bgFill)

                    val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = 0xFF64748B.toInt()
                        textSize = 7.4f * sc
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val vp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = color
                        textSize = 15f * sc
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    c.drawText(label, x + 12f * sc, kpiY + 14f * sc, lp)
                    c.drawText(value, x + 12f * sc, kpiY + 34f * sc, vp)
                }

                // Table header
                val ty = kpiY + kpiH + 12f * sc
                bgFill.color = 0xFF1E293B.toInt()
                c.drawRect(margin.toFloat(), ty, (margin + contentW).toFloat(), ty + tblHdrH, bgFill)
                val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 8.4f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                var cx = margin.toFloat()
                colHeaders.forEachIndexed { idx, h ->
                    val cw = contentW * colWeights[idx]
                    c.drawText(h, cx + 6f * sc, ty + 19f * sc, thPaint)
                    cx += cw
                }

                pages.add(bmp)
                return c
            }

            var canvas = startAttendancePage(false)
            var curY = margin + 58f * sc + 10f * sc + 42f * sc + 12f * sc + tblHdrH
            val maxBottomY = pageH - margin - 60f * sc

            if (attendances.isEmpty()) {
                val emptyP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF64748B.toInt()
                    textSize = 11f * sc
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Belum ada data absensi subkontraktor pada tanggal $date.", pageW / 2f, curY + 50f * sc, emptyP)
            } else {
                val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 8.2f * sc
                }
                val cellBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 8.2f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                attendances.forEachIndexed { idx, att ->
                    if (curY + rowH > maxBottomY) {
                        canvas = startAttendancePage(true)
                        curY = margin + 58f * sc + 10f * sc + 42f * sc + 12f * sc + tblHdrH
                    }
                    bgFill.color = if (idx % 2 == 0) Color.WHITE else 0xFFF8FAFC.toInt()
                    canvas.drawRect(margin.toFloat(), curY, (margin + contentW).toFloat(), curY + rowH, bgFill)
                    canvas.drawRect(margin.toFloat(), curY, (margin + contentW).toFloat(), curY + rowH, borderStroke)

                    val projDisplay = att.projectName.ifBlank { project.name }
                    val values = listOf(
                        "${idx + 1}",
                        att.workerName,
                        att.vendorName,
                        att.role,
                        "$projDisplay • ${att.zone}",
                        att.checkInTime.ifBlank { "-" },
                        att.checkOutTime.ifBlank { "-" },
                        if (att.apdChecked) "OK" else "NO",
                        att.status,
                        att.notes.ifBlank { "-" }
                    )
                    var cx = margin.toFloat()
                    values.forEachIndexed { cIdx, v ->
                        val cw = contentW * colWeights[cIdx]
                        val paintToUse = when (cIdx) {
                            1, 8 -> TextPaint(cellBold).apply {
                                if (cIdx == 8) color = attendanceStatusColorInt(att.status)
                            }
                            7 -> TextPaint(cellBold).apply {
                                color = if (att.apdChecked) 0xFF059669.toInt() else 0xFFE11D48.toInt()
                            }
                            else -> cellPaint
                        }
                        canvas.drawText(
                            ellipsize(v, paintToUse, cw - 10f * sc),
                            cx + 6f * sc,
                            curY + 21f * sc,
                            paintToUse
                        )
                        cx += cw
                    }
                    curY += rowH
                }
            }

            // Signature footer on last attendance page
            drawSubkonSignatureFooter(canvas, margin.toFloat(), contentW.toFloat(), (pageH - margin - 46f * sc), sc)
        }

        // ---- SECTION 2: Activity Report Cards (2-column) ----
        if (activities.isNotEmpty()) {
            val colGap = 12f * sc
            val colW = (contentW - colGap) / 2f
            val colHeights = FloatArray(2)
            var actCanvas: Canvas? = null

            val totalAct = activities.size
            val completedAct = activities.count { it.status == ActivityStatuses.COMPLETED }
            val inProgAct = activities.count { it.status == ActivityStatuses.IN_PROGRESS }
            val blockedAct = activities.count { it.status == ActivityStatuses.BLOCKED }
            val avgProg = if (totalAct > 0) activities.map { it.progressPercent }.average().roundToInt() else 0
            val totalMp = activities.sumOf { it.manpowerCount }

            fun startActivityPage(isCont: Boolean) {
                val bmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(Color.WHITE)

                val hdrH = 54f * sc
                bgFill.color = 0xFF0F172A.toInt()
                c.drawRect(margin.toFloat(), margin.toFloat(), (margin + contentW).toFloat(), margin + hdrH, bgFill)
                bgFill.color = 0xFFEA580C.toInt()
                c.drawRect(margin.toFloat(), margin.toFloat(), margin + 8f * sc, margin + hdrH, bgFill)

                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 15f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(
                    "SIRO-2703 — SUBCONTRACTOR ACTIVITY REPORT${if (isCont) " (LANJUTAN)" else ""}",
                    margin + 18f * sc,
                    margin + 23f * sc,
                    tPaint
                )
                val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    textSize = 9f * sc
                }
                c.drawText(
                    "Project: ${project.name}  |  Date: $date  |  Activities: $totalAct  |  Completed: $completedAct  |  In Progress: $inProgAct  |  Blocked: $blockedAct  |  Avg: $avgProg%  |  Manpower: $totalMp",
                    margin + 18f * sc,
                    margin + 42f * sc,
                    sPaint
                )

                val startY = margin + hdrH + 12f * sc
                colHeights[0] = startY
                colHeights[1] = startY
                actCanvas = c
                pages.add(bmp)
            }

            startActivityPage(false)

            activities.forEach { act ->
                val hasPhotos = act.photos.isNotEmpty()
                val hasBlocker = act.blockers.isNotBlank()
                val cardH = (182f + (if (hasBlocker) 34f else 0f) + (if (hasPhotos) 118f else 0f)) * sc

                var targetCol = if (colHeights[0] <= colHeights[1]) 0 else 1
                if (colHeights[targetCol] + cardH > pageH - margin) {
                    val other = 1 - targetCol
                    if (colHeights[other] + cardH <= pageH - margin) {
                        targetCol = other
                    } else {
                        startActivityPage(true)
                        targetCol = 0
                    }
                }
                val c = actCanvas!!
                val x = margin + targetCol * (colW + colGap)
                val y = colHeights[targetCol]

                bgFill.color = Color.WHITE
                c.drawRect(x, y, x + colW, y + cardH, bgFill)
                c.drawRect(x, y, x + colW, y + cardH, borderStroke)

                val topH = 36f * sc
                bgFill.color = 0xFFF1F5F9.toInt()
                c.drawRect(x, y, x + colW, y + topH, bgFill)
                c.drawRect(x, y, x + colW, y + topH, borderStroke)

                bgFill.color = activityStatusColorInt(act.status)
                c.drawRect(x, y, x + 6f * sc, y + cardH, bgFill)

                val tx = x + 13f * sc
                val tw = colW - 22f * sc
                val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 9.8f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(ellipsize(act.activityTitle, titleP, tw), tx, y + 15f * sc, titleP)

                val metaP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF475569.toInt()
                    textSize = 7.6f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val ptwTag = if (act.permitNumber.isNotBlank()) " • ${act.permitNumber}" else ""
                c.drawText(
                    ellipsize("${act.vendorName} • ${act.shift} • ${act.status.uppercase()}$ptwTag", metaP, tw),
                    tx,
                    y + 29f * sc,
                    metaP
                )

                var by = y + topH + 14f * sc
                val labelP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0F172A.toInt()
                    textSize = 8.2f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val valP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF334155.toInt()
                    textSize = 8.2f * sc
                }

                val projDisplay = act.projectName.ifBlank { project.name }
                c.drawText(
                    ellipsize("Project: $projDisplay  |  Zona Kerja: ${act.zone}", labelP, tw),
                    tx,
                    by,
                    labelP
                )
                by += 13f * sc
                c.drawText(
                    ellipsize("Kategori: ${act.category.ifBlank { "-" }}  |  Manpower: ${act.manpowerCount} Org", valP, tw),
                    tx,
                    by,
                    valP
                )
                by += 14f * sc

                // Progress bar
                val barW = tw - 48f * sc
                val barH = 9f * sc
                bgFill.color = 0xFFE2E8F0.toInt()
                c.drawRoundRect(RectF(tx, by - 7f * sc, tx + barW, by - 7f * sc + barH), 4f * sc, 4f * sc, bgFill)
                bgFill.color = activityStatusColorInt(act.status)
                val fillW = barW * (act.progressPercent.coerceIn(0, 100) / 100f)
                c.drawRoundRect(RectF(tx, by - 7f * sc, tx + fillW, by - 7f * sc + barH), 4f * sc, 4f * sc, bgFill)
                c.drawText("${act.progressPercent}%", tx + barW + 8f * sc, by + 1f * sc, labelP)
                by += 15f * sc

                if (act.targetOutput.isNotBlank() || act.actualOutput.isNotBlank()) {
                    c.drawText(
                        ellipsize("Target: ${act.targetOutput.ifBlank { "-" }}  |  Aktual: ${act.actualOutput.ifBlank { "-" }}", labelP, tw),
                        tx,
                        by,
                        labelP
                    )
                    by += 14f * sc
                }

                c.drawText("Deskripsi:", tx, by, labelP)
                by = drawWrappedText(c, act.description.ifBlank { "-" }, tx + 52f * sc, by, tw - 52f * sc, 10.6f * sc, 3, valP)

                if (hasBlocker) {
                    by += 4f * sc
                    val bBoxH = 26f * sc
                    bgFill.color = 0xFFFFF1F2.toInt()
                    c.drawRect(tx, by - 10f * sc, tx + tw, by - 10f * sc + bBoxH, bgFill)
                    val bP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFBE123C.toInt()
                        textSize = 7.8f * sc
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    drawWrappedText(c, "Kendala: ${act.blockers}", tx + 6f * sc, by + 1f * sc, tw - 12f * sc, 9.6f * sc, 2, bP)
                    by += bBoxH
                }

                if (hasPhotos) {
                    val mediaY = y + cardH - 110f * sc
                    val mediaH = 98f * sc
                    val maxItems = min(act.photos.size, 3)
                    val slotGap = 8f * sc
                    val slotW = (tw - (maxItems - 1) * slotGap) / maxItems
                    var mX = tx
                    val capP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF334155.toInt()
                        textSize = 7f * sc
                    }
                    for (pIdx in 0 until maxItems) {
                        val ph = act.photos[pIdx]
                        val pBmp = media.decodeSampledBitmapFromFile(ph.filePath, 500)
                        if (pBmp != null) {
                            val capRes = 12f * sc
                            val availH = mediaH - capRes
                            val ratio = min(slotW / max(pBmp.width, 1), availH / max(pBmp.height, 1))
                            val dW = pBmp.width * ratio
                            val dH = pBmp.height * ratio
                            val dX = mX + (slotW - dW) / 2f
                            val dY = mediaY + (availH - dH) / 2f
                            c.drawBitmap(pBmp, null, RectF(dX, dY, dX + dW, dY + dH), null)
                            c.drawRect(dX, dY, dX + dW, dY + dH, borderStroke)
                            c.drawText(
                                (ph.caption.ifBlank { "Foto #${pIdx + 1}" }).take(22),
                                dX,
                                dY + dH + 9f * sc,
                                capP
                            )
                            pBmp.recycle()
                        }
                        mX += slotW + slotGap
                    }
                }

                colHeights[targetCol] += cardH + 10f * sc
            }
        }

        // ---- SECTION 3: Warehouse Material Withdrawal Log Pages ----
        if (materials.isNotEmpty()) {
            val matColWeights = floatArrayOf(0.05f, 0.22f, 0.10f, 0.16f, 0.18f, 0.13f, 0.16f)
            val matHeaders = listOf("No", "Nama Material", "Qty", "Vendor / Subkon", "Project / Zona Kerja", "Diambil Oleh", "Catatan")
            val mRowH = 34f * sc
            val mHdrH = 30f * sc

            fun startMaterialPage(isCont: Boolean): Canvas {
                val bmp = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(Color.WHITE)

                val hdrH = 54f * sc
                bgFill.color = 0xFF0F172A.toInt()
                c.drawRect(margin.toFloat(), margin.toFloat(), (margin + contentW).toFloat(), margin + hdrH, bgFill)
                bgFill.color = 0xFF059669.toInt()
                c.drawRect(margin.toFloat(), margin.toFloat(), margin + 8f * sc, margin + hdrH, bgFill)

                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 15f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawText(
                    "SIRO-2703 — LOG PENGAMBILAN MATERIAL GUDANG${if (isCont) " (LANJUTAN)" else ""}",
                    margin + 18f * sc,
                    margin + 23f * sc,
                    tPaint
                )
                val sPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt()
                    textSize = 9f * sc
                }
                c.drawText(
                    "Project: ${project.name}  |  Date: $date  |  Total Transaksi: ${materials.size}",
                    margin + 18f * sc,
                    margin + 42f * sc,
                    sPaint
                )

                val ty = margin + hdrH + 12f * sc
                bgFill.color = 0xFF1E293B.toInt()
                c.drawRect(margin.toFloat(), ty, (margin + contentW).toFloat(), ty + mHdrH, bgFill)
                val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 8.4f * sc
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                var cx = margin.toFloat()
                matHeaders.forEachIndexed { idx, h ->
                    val cw = contentW * matColWeights[idx]
                    c.drawText(h, cx + 6f * sc, ty + 19f * sc, thPaint)
                    cx += cw
                }
                pages.add(bmp)
                return c
            }

            var mc = startMaterialPage(false)
            var mY = margin + 54f * sc + 12f * sc + mHdrH
            val maxBottom = pageH - margin - 54f * sc
            val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 8.2f * sc
            }
            val cellBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F172A.toInt()
                textSize = 8.2f * sc
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            materials.forEachIndexed { idx, mat ->
                if (mY + mRowH > maxBottom) {
                    mc = startMaterialPage(true)
                    mY = margin + 54f * sc + 12f * sc + mHdrH
                }
                bgFill.color = if (idx % 2 == 0) Color.WHITE else 0xFFF8FAFC.toInt()
                mc.drawRect(margin.toFloat(), mY, (margin + contentW).toFloat(), mY + mRowH, bgFill)
                mc.drawRect(margin.toFloat(), mY, (margin + contentW).toFloat(), mY + mRowH, borderStroke)

                val qtyStr = if (mat.quantity == mat.quantity.toLong().toDouble()) {
                    "${mat.quantity.toLong()} ${mat.unit}"
                } else {
                    "${mat.quantity} ${mat.unit}"
                }
                val projDisplay = mat.projectName.ifBlank { project.name }
                val vals = listOf(
                    "${idx + 1}",
                    mat.materialName,
                    qtyStr,
                    mat.vendorName,
                    "$projDisplay • ${mat.zone}",
                    mat.takenBy,
                    mat.notes.ifBlank { "-" }
                )
                var cx = margin.toFloat()
                vals.forEachIndexed { cIdx, v ->
                    val cw = contentW * matColWeights[cIdx]
                    val p = if (cIdx == 1 || cIdx == 2) cellBold else cellPaint
                    mc.drawText(ellipsize(v, p, cw - 10f * sc), cx + 6f * sc, mY + 21f * sc, p)
                    cx += cw
                }
                mY += mRowH
            }
            drawSubkonSignatureFooter(mc, margin.toFloat(), contentW.toFloat(), (pageH - margin - 46f * sc), sc)
        }

        pages
    }

    private fun drawSubkonSignatureFooter(canvas: Canvas, marginX: Float, contentW: Float, topY: Float, sc: Float) {
        val boxW = 240f * sc
        val boxH = 42f * sc
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f * sc
        }
        val lblP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 7.4f * sc
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 8.4f * sc
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val x1 = marginX + contentW - boxW * 2 - 10f * sc
        val x2 = marginX + contentW - boxW
        canvas.drawRect(x1, topY, x1 + boxW, topY + boxH, stroke)
        canvas.drawRect(x2, topY, x2 + boxW, topY + boxH, stroke)
        canvas.drawText("Prepared By (Field Tech):", x1 + 8f * sc, topY + 12f * sc, lblP)
        canvas.drawText("Verified By (Supervisor / HSE):", x2 + 8f * sc, topY + 12f * sc, lblP)
        canvas.drawText("________________________", x1 + 8f * sc, topY + 33f * sc, valP)
        canvas.drawText("________________________", x2 + 8f * sc, topY + 33f * sc, valP)
    }

    private fun attendanceStatusColorInt(status: String): Int = when (status) {
        AttendanceStatuses.PRESENT -> 0xFF059669.toInt()
        AttendanceStatuses.OVERTIME -> 0xFF0284C7.toInt()
        AttendanceStatuses.PERMIT, AttendanceStatuses.SICK -> 0xFFD97706.toInt()
        AttendanceStatuses.ABSENT -> 0xFFE11D48.toInt()
        else -> 0xFF475569.toInt()
    }

    private fun activityStatusColorInt(status: String): Int = when (status) {
        ActivityStatuses.COMPLETED -> 0xFF059669.toInt()
        ActivityStatuses.IN_PROGRESS -> 0xFFEA580C.toInt()
        ActivityStatuses.BLOCKED -> 0xFFE11D48.toInt()
        else -> 0xFF64748B.toInt()
    }

    suspend fun exportAndShareSubkonReport(
        project: Project,
        date: String,
        attendances: List<SubkonAttendance>,
        activities: List<SubkonActivity>,
        paperSize: ExportPaperSize,
        format: ExportFormat,
        materials: List<MaterialLogDoc> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val bitmaps = buildSubkonReportBitmaps(project, date, attendances, activities, paperSize, materials)
        if (bitmaps.isEmpty()) return@withContext "Tidak ada data subkon untuk diekspor"

        val safeProj = project.name.replace(Regex("[^A-Za-z0-9_-]+"), "_")
        val baseName = "SIRO-2703_Subkon_${safeProj}_$date"
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }

        try {
            val savedFile: File
            val mimeType: String
            when (format) {
                ExportFormat.PDF -> {
                    val pdf = PdfDocument()
                    bitmaps.forEachIndexed { idx, bmp ->
                        val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                        val page = pdf.startPage(pageInfo)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        pdf.finishPage(page)
                    }
                    savedFile = File(exportDir, "$baseName.pdf")
                    FileOutputStream(savedFile).use { fos -> pdf.writeTo(fos) }
                    pdf.close()
                    mimeType = "application/pdf"
                    saveToDownloadsMediaStore(savedFile, "$baseName.pdf", mimeType)
                }
                ExportFormat.PNG, ExportFormat.JPG -> {
                    val ext = if (format == ExportFormat.PNG) "png" else "jpg"
                    mimeType = if (format == ExportFormat.PNG) "image/png" else "image/jpeg"
                    val compFmt = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    var firstFile: File? = null
                    bitmaps.forEachIndexed { idx, bmp ->
                        val fName = if (bitmaps.size > 1) "${baseName}_page${idx + 1}.$ext" else "$baseName.$ext"
                        val outFile = File(exportDir, fName)
                        FileOutputStream(outFile).use { fos -> bmp.compress(compFmt, 92, fos) }
                        saveToDownloadsMediaStore(outFile, fName, mimeType)
                        if (firstFile == null) firstFile = outFile
                    }
                    savedFile = firstFile!!
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", savedFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, baseName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Bagikan Laporan Subkon")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(chooser) }
            }

            "${format.name} Laporan Subkon tersimpan (${bitmaps.size} halaman)"
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun printSubkonReport(
        project: Project,
        date: String,
        attendances: List<SubkonAttendance>,
        activities: List<SubkonActivity>,
        paperSize: ExportPaperSize,
        materials: List<MaterialLogDoc> = emptyList()
    ) {
        val bitmaps = buildSubkonReportBitmaps(project, date, attendances, activities, paperSize, materials)
        if (bitmaps.isEmpty()) return

        withContext(Dispatchers.Main) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return@withContext
            val jobName = "SIRO-2703_Subkon_${project.name}_$date"
            val mediaSize = if (paperSize == ExportPaperSize.A3) {
                PrintAttributes.MediaSize.ISO_A3.asLandscape()
            } else {
                PrintAttributes.MediaSize.ISO_A4.asLandscape()
            }
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()

            printManager.print(jobName, object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(bitmaps.size)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val pdf = PdfDocument()
                    try {
                        bitmaps.forEachIndexed { idx, bmp ->
                            if (cancellationSignal?.isCanceled == true) {
                                pdf.close()
                                callback.onWriteCancelled()
                                return
                            }
                            val pInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                            val p = pdf.startPage(pInfo)
                            p.canvas.drawBitmap(bmp, 0f, 0f, null)
                            pdf.finishPage(p)
                        }
                        FileOutputStream(destination.fileDescriptor).use { fos -> pdf.writeTo(fos) }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    } finally {
                        pdf.close()
                    }
                }

                override fun onFinish() {
                    bitmaps.forEach { if (!it.isRecycled) it.recycle() }
                }
            }, attrs)
        }
    }

    suspend fun exportSubkonCsv(
        projectName: String,
        date: String,
        attendances: List<SubkonAttendance>,
        activities: List<SubkonActivity>,
        materials: List<MaterialLogDoc>,
        scopeLabel: String
    ): String = withContext(Dispatchers.IO) {
        fun csvCell(v: String): String {
            val sanitized = if (v.startsWith("=") || v.startsWith("+") || v.startsWith("-") || v.startsWith("@")) "'$v" else v
            return "\"${sanitized.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ")}\""
        }

        val sb = StringBuilder("\uFEFF")
        sb.appendLine("SIRO-2703 REKAP GABUNGAN (${scopeLabel.uppercase()}) - Tanggal: $date - Project: $projectName")
        sb.appendLine()
        sb.appendLine("=== ABSEN KEHADIRAN SUBKON ===")
        sb.appendLine("Tanggal,Project,Vendor,Zona Kerja,Nama Pekerja,Role,Shift,Status,Masuk,Pulang,APD,Catatan")
        attendances.forEach { a ->
            sb.appendLine(
                listOf(
                    a.date, a.projectName.ifBlank { projectName }, a.vendorName, a.zone,
                    a.workerName, a.role, a.shift, a.status, a.checkInTime, a.checkOutTime,
                    if (a.apdChecked) "OK" else "BELUM", a.notes
                ).joinToString(",") { csvCell(it) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== ACTIVITY REPORT SUBKON ===")
        sb.appendLine("Tanggal,Project,Vendor,Zona Kerja,Kategori,Judul Activity,Shift,Status,Progress %,Manpower,Target,Aktual,PTW,Kendala,Deskripsi")
        activities.forEach { act ->
            sb.appendLine(
                listOf(
                    act.date, act.projectName.ifBlank { projectName }, act.vendorName, act.zone,
                    act.category, act.activityTitle, act.shift, act.status, "${act.progressPercent}%",
                    act.manpowerCount.toString(), act.targetOutput, act.actualOutput,
                    act.permitNumber, act.blockers, act.description
                ).joinToString(",") { csvCell(it) }
            )
        }
        sb.appendLine()
        sb.appendLine("=== PENGAMBILAN MATERIAL GUDANG ===")
        sb.appendLine("Tanggal,Project,Vendor,Zona Kerja,Nama Material,Qty,Satuan,Diambil Oleh,Catatan")
        materials.forEach { m ->
            val q = if (m.quantity == m.quantity.toLong().toDouble()) m.quantity.toLong().toString() else m.quantity.toString()
            sb.appendLine(
                listOf(
                    m.date, m.projectName.ifBlank { projectName }, m.vendorName, m.zone,
                    m.materialName, q, m.unit, m.takenBy, m.notes
                ).joinToString(",") { csvCell(it) }
            )
        }

        val safeScope = scopeLabel.replace(Regex("[^A-Za-z0-9_-]+"), "_")
        val fileName = "SIRO-2703_Rekap_${safeScope}_$date.csv"
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        saveToDownloadsMediaStore(outFile, fileName, "text/csv")

        withContext(Dispatchers.Main) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan / Buka Rekap CSV (Excel)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
        }
        "CSV Excel tersimpan: $fileName"
    }

    private fun saveToDownloadsMediaStore(sourceFile: File, displayName: String, mimeType: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SIRO-2703")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
        }
    }

    private data class LayoutSpec(val width: Int, val height: Int, val isLandscape: Boolean, val rotateDrawing90: Boolean)

    private fun resolveLayoutSpec(
        paperSize: ExportPaperSize,
        orientation: ExportOrientation,
        rawW: Int,
        rawH: Int
    ): LayoutSpec {
        val longSide = if (paperSize == ExportPaperSize.A3) 2480 else 1754
        val shortSide = if (paperSize == ExportPaperSize.A3) 1754 else 1240
        val drawingLandscape = rawW >= rawH
        var rotate90 = false
        val paperLandscape = when (orientation) {
            ExportOrientation.PORTRAIT -> false
            ExportOrientation.LANDSCAPE -> true
            ExportOrientation.ROTATE_90 -> {
                rotate90 = true
                !drawingLandscape
            }
            ExportOrientation.AUTO -> drawingLandscape
        }
        return if (paperLandscape) {
            LayoutSpec(longSide, shortSide, true, rotate90)
        } else {
            LayoutSpec(shortSide, longSide, false, rotate90)
        }
    }

    private fun drawFittedBitmap(canvas: Canvas, src: Bitmap, box: RectF, rotate90: Boolean) {
        val effW = (if (rotate90) src.height else src.width).toFloat()
        val effH = (if (rotate90) src.width else src.height).toFloat()
        val sc = min(box.width() / max(effW, 1f), box.height() / max(effH, 1f))
        val drawW = effW * sc
        val drawH = effH * sc
        val drawX = box.left + (box.width() - drawW) / 2f
        val drawY = box.top + (box.height() - drawH) / 2f

        canvas.save()
        if (rotate90) {
            canvas.translate(drawX + drawW / 2f, drawY + drawH / 2f)
            canvas.rotate(90f)
            canvas.drawBitmap(src, null, RectF(-drawH / 2f, -drawW / 2f, drawH / 2f, drawW / 2f), null)
        } else {
            canvas.drawBitmap(src, null, RectF(drawX, drawY, drawX + drawW, drawY + drawH), null)
        }
        canvas.restore()

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(drawX, drawY, drawX + drawW, drawY + drawH, border)
    }

    private fun drawMarking(canvas: Canvas, marking: TrunkingMarking, project: Project) {
        val st = project.statuses.firstOrNull { it.id == marking.statusId } ?: project.statuses.first()
        val colorInt = parseHexColor(st.colorHex).toInt()
        val alphaColor = Color.argb(184, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = alphaColor
            strokeWidth = marking.width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
        }
        canvas.drawLine(marking.start.x, marking.start.y, marking.end.x, marking.end.y, paint)
    }

    private fun drawIssuePin(canvas: Canvas, issue: IssueItem) {
        val marker = issue.marker ?: return
        canvas.save()
        canvas.translate(marker.x, marker.y)

        val pinPath = Path().apply {
            moveTo(0f, 0f)
            cubicTo(-13f, -12f, -16f, -24f, -16f, -29f)
            arcTo(RectF(-16f, -45f, 16f, -13f), 180f, 180f, false)
            cubicTo(16f, -24f, 13f, -12f, 0f, 0f)
            close()
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = issueStatusColorInt(issue.status) }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawPath(pinPath, fillPaint)
        canvas.drawPath(pinPath, strokePaint)

        val exclPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("!", 0f, -23.5f, exclPaint)

        val tagText = issue.code.ifBlank { "ISS" }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tw = tagPaint.measureText(tagText) + 12f
        val bgTag = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
        canvas.drawRect(-tw / 2f, -62f, tw / 2f, -45f, bgTag)
        canvas.drawText(tagText, 0f, -50f, tagPaint)

        canvas.restore()
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        maxLines: Int,
        paint: TextPaint
    ): Float {
        val words = text.replace(Regex("\\s+"), " ").trim().split(" ")
        var line = ""
        var y = startY
        var count = 0
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                count++
                if (count >= maxLines) {
                    canvas.drawText(ellipsize(line, paint, maxWidth), x, y, paint)
                    return y + lineHeight
                }
                canvas.drawText(line, x, y, paint)
                line = word
                y += lineHeight
            } else {
                line = test
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, x, y, paint)
            y += lineHeight
        }
        return y
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        val bounds = Rect()
        while (trimmed.length > 3) {
            trimmed = trimmed.dropLast(1)
            paint.getTextBounds("$trimmed…", 0, trimmed.length + 1, bounds)
            if (paint.measureText("$trimmed…") <= maxWidth) return "$trimmed…"
        }
        return text.take(3)
    }
}
