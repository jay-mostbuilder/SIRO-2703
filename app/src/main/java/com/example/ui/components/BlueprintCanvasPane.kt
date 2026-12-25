package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DrawingTool
import com.example.data.IssueItem
import com.example.data.IssueStatuses
import com.example.data.MediaStorageHelper
import com.example.data.TrunkingMarking
import com.example.data.TrunkingPoint
import com.example.data.issueStatusColorInt
import com.example.data.parseHexColor
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Red600
import com.example.ui.theme.Rose50
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.Sky50
import com.example.ui.theme.Sky600
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.viewmodel.SiroUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private sealed class DragTarget {
    data class Start(val markingId: String) : DragTarget()
    data class End(val markingId: String) : DragTarget()
    data class MoveMarking(val markingId: String) : DragTarget()
    data class MoveIssue(val issueId: String) : DragTarget()
}

@Composable
fun BlueprintCanvasPane(
    state: SiroUiState,
    media: MediaStorageHelper,
    onSetTool: (DrawingTool) -> Unit,
    onSelectStatus: (String) -> Unit,
    onCycleStrokeWidth: () -> Unit,
    onAddMarking: (TrunkingPoint, TrunkingPoint) -> Unit,
    onCommitMarking: (TrunkingMarking) -> Unit,
    onSelectMarking: (String?) -> Unit,
    onChangeSelectedStatus: (String) -> Unit,
    onChangeSelectedWidth: (Float) -> Unit,
    onCopySelected: () -> Unit,
    onCutSelected: () -> Unit,
    onPaste: () -> Unit,
    onDeleteSelected: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onSelectIssuePin: (String?) -> Unit,
    onMoveIssuePin: (String, TrunkingPoint) -> Unit,
    onOpenIssueEditor: (String?, TrunkingPoint?) -> Unit,
    onRemoveIssuePin: (IssueItem) -> Unit,
    onSwitchSheet: (String) -> Unit,
    onAddSheet: () -> Unit,
    onUploadBlueprint: () -> Unit
) {
    val proj = state.activeProject ?: return
    val rep = state.activeReport ?: return
    val activeSheet = proj.activeSheet
    val sheetMarkings = remember(rep.markings, activeSheet.id, proj.defaultSheetId) {
        rep.markingsForSheet(activeSheet.id, proj.defaultSheetId)
    }
    val sheetIssues = remember(state.projectIssues, activeSheet.id, proj.defaultSheetId) {
        state.projectIssues.filter { (it.sheetId.ifBlank { proj.defaultSheetId }) == activeSheet.id && it.marker != null }
    }

    var blueprintBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var draftLine by remember { mutableStateOf<Pair<TrunkingPoint, TrunkingPoint>?>(null) }
    var liveMarking by remember { mutableStateOf<TrunkingMarking?>(null) }
    var liveIssuePos by remember { mutableStateOf<Pair<String, TrunkingPoint>?>(null) }

    fun resetViewport(bmp: Bitmap? = blueprintBitmap, size: IntSize = canvasSize) {
        if (bmp == null || size.width <= 0 || size.height <= 0) return
        val sX = (size.width - 32f) / bmp.width.toFloat()
        val sY = (size.height - 32f) / bmp.height.toFloat()
        val fit = min(min(sX, sY), 1.5f).coerceAtLeast(0.15f)
        scale = fit
        offsetX = (size.width - bmp.width * fit) / 2f
        offsetY = (size.height - bmp.height * fit) / 2f
    }

    LaunchedEffect(activeSheet.id, activeSheet.blueprintPath) {
        val loaded = if (activeSheet.blueprintPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                media.decodeSampledBitmapFromFile(activeSheet.blueprintPath, 2048)
            }
        } else null
        blueprintBitmap = loaded
        resetViewport(loaded, canvasSize)
    }

    // Center on issue marker when user taps "Lihat di Denah" from Issues tab
    LaunchedEffect(state.focusIssueRequestId) {
        val target = state.focusIssueMarker ?: return@LaunchedEffect
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val nextScale = max(scale, 1.1f).coerceAtMost(4f)
            scale = nextScale
            offsetX = canvasSize.width / 2f - target.x * nextScale
            offsetY = canvasSize.height / 2f - target.y * nextScale
        }
    }

    fun zoomBy(factor: Float) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val cx = canvasSize.width / 2f
        val cy = canvasSize.height / 2f
        val nextScale = (scale * factor).coerceIn(0.2f, 5f)
        offsetX = cx - ((cx - offsetX) / scale) * nextScale
        offsetY = cy - ((cy - offsetY) / scale) * nextScale
        scale = nextScale
    }

    val latestTool by rememberUpdatedState(state.activeTool)
    val latestMarkings by rememberUpdatedState(sheetMarkings)
    val latestIssues by rememberUpdatedState(sheetIssues)
    val latestSelectedMarkingId by rememberUpdatedState(state.selectedMarkingId)
    val latestEditable by rememberUpdatedState(state.canEditReport(rep))
    val latestHasBlueprint by rememberUpdatedState(activeSheet.blueprintPath.isNotBlank())
    val latestScale by rememberUpdatedState(scale)
    val latestOffsetX by rememberUpdatedState(offsetX)
    val latestOffsetY by rememberUpdatedState(offsetY)

    val activeStatusColor = remember(proj.statuses, state.activeStatusId) {
        val hex = proj.statuses.firstOrNull { it.id == state.activeStatusId }?.colorHex ?: "#22C55E"
        Color(parseHexColor(hex))
    }
    val selectedMarking = remember(sheetMarkings, state.selectedMarkingId) {
        sheetMarkings.firstOrNull { it.id == state.selectedMarkingId }
    }
    val selectedIssue = remember(sheetIssues, state.selectedIssueId) {
        sheetIssues.firstOrNull { it.id == state.selectedIssueId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Drawing viewport with grid background
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Slate200)
                .onSizeChanged { newSize ->
                    val wasEmpty = canvasSize == IntSize.Zero
                    canvasSize = newSize
                    if (wasEmpty && blueprintBitmap != null) {
                        resetViewport(blueprintBitmap, newSize)
                    }
                }
        ) {
            // Interactive Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("blueprint_canvas")
                    .pointerInput(activeSheet.id, rep.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startScreen = down.position
                            var totalMove = 0f
                            var twoFingerMode = false

                            fun toBp(p: Offset): TrunkingPoint = TrunkingPoint(
                                x = (p.x - latestOffsetX) / max(latestScale, 0.05f),
                                y = (p.y - latestOffsetY) / max(latestScale, 0.05f)
                            )

                            val startBp = toBp(startScreen)
                            var dragTarget: DragTarget? = null
                            var lastBp = startBp

                            // Initialize single-finger action based on tool
                            when (latestTool) {
                                DrawingTool.LINE -> {
                                    if (latestEditable && latestHasBlueprint) {
                                        draftLine = startBp to startBp
                                    }
                                }
                                DrawingTool.SELECT -> {
                                    if (latestEditable) {
                                        val hitIssue = findIssueNear(startBp, latestIssues, latestScale)
                                        if (hitIssue != null) {
                                            onSelectIssuePin(hitIssue.id)
                                            dragTarget = DragTarget.MoveIssue(hitIssue.id)
                                        } else {
                                            val selMk = latestMarkings.firstOrNull { it.id == latestSelectedMarkingId }
                                            val handleRadius = 22f / max(latestScale, 0.25f)
                                            if (selMk != null) {
                                                when {
                                                    hypot(startBp.x - selMk.start.x, startBp.y - selMk.start.y) <= handleRadius -> {
                                                        dragTarget = DragTarget.Start(selMk.id)
                                                        liveMarking = selMk
                                                    }
                                                    hypot(startBp.x - selMk.end.x, startBp.y - selMk.end.y) <= handleRadius -> {
                                                        dragTarget = DragTarget.End(selMk.id)
                                                        liveMarking = selMk
                                                    }
                                                    isPointNearLine(startBp, selMk) -> {
                                                        dragTarget = DragTarget.MoveMarking(selMk.id)
                                                        liveMarking = selMk
                                                    }
                                                }
                                            }
                                            if (dragTarget == null) {
                                                val foundMk = latestMarkings.lastOrNull { isPointNearLine(startBp, it) }
                                                onSelectMarking(foundMk?.id)
                                            }
                                        }
                                    }
                                }
                                else -> Unit
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    twoFingerMode = true
                                    draftLine = null
                                    liveMarking = null
                                    liveIssuePos = null
                                    dragTarget = null

                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.changes.firstOrNull { it.pressed }?.position ?: startScreen
                                    val nextScale = (scale * zoomChange).coerceIn(0.2f, 5f)
                                    val realZoom = nextScale / scale
                                    offsetX = centroid.x - (centroid.x - offsetX) * realZoom + panChange.x
                                    offsetY = centroid.y - (centroid.y - offsetY) * realZoom + panChange.y
                                    scale = nextScale
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    // Pointer released
                                    if (!twoFingerMode) {
                                        when (latestTool) {
                                            DrawingTool.LINE -> {
                                                val dl = draftLine
                                                if (dl != null) {
                                                    val dist = hypot(dl.second.x - dl.first.x, dl.second.y - dl.first.y)
                                                    if (dist > 6f) onAddMarking(dl.first, dl.second)
                                                }
                                            }
                                            DrawingTool.ISSUE -> {
                                                if (totalMove < 18f && latestHasBlueprint) {
                                                    val hit = findIssueNear(toBp(change.position), latestIssues, latestScale)
                                                    if (hit != null) {
                                                        onSelectIssuePin(hit.id)
                                                        onOpenIssueEditor(hit.id, null)
                                                    } else {
                                                        onOpenIssueEditor(null, toBp(change.position))
                                                    }
                                                }
                                            }
                                            DrawingTool.SELECT -> {
                                                val lm = liveMarking
                                                if (lm != null && totalMove > 4f) {
                                                    onCommitMarking(lm)
                                                }
                                                val li = liveIssuePos
                                                if (li != null && totalMove > 4f) {
                                                    onMoveIssuePin(li.first, li.second)
                                                }
                                            }
                                            DrawingTool.PAN -> Unit
                                        }
                                    }
                                    draftLine = null
                                    liveMarking = null
                                    liveIssuePos = null
                                    dragTarget = null
                                    break
                                }

                                val delta = change.position - change.previousPosition
                                totalMove += hypot(delta.x, delta.y)

                                if (twoFingerMode) {
                                    change.consume()
                                    continue
                                }

                                when (latestTool) {
                                    DrawingTool.PAN -> {
                                        offsetX += delta.x
                                        offsetY += delta.y
                                        change.consume()
                                    }
                                    DrawingTool.LINE -> {
                                        draftLine?.let { (s, _) ->
                                            draftLine = s to toBp(change.position)
                                        }
                                        change.consume()
                                    }
                                    DrawingTool.SELECT -> {
                                        val bp = toBp(change.position)
                                        when (val dt = dragTarget) {
                                            is DragTarget.Start -> {
                                                liveMarking = liveMarking?.copy(start = bp)
                                            }
                                            is DragTarget.End -> {
                                                liveMarking = liveMarking?.copy(end = bp)
                                            }
                                            is DragTarget.MoveMarking -> {
                                                val dx = bp.x - lastBp.x
                                                val dy = bp.y - lastBp.y
                                                liveMarking = liveMarking?.let { m ->
                                                    m.copy(
                                                        start = TrunkingPoint(m.start.x + dx, m.start.y + dy),
                                                        end = TrunkingPoint(m.end.x + dx, m.end.y + dy)
                                                    )
                                                }
                                            }
                                            is DragTarget.MoveIssue -> {
                                                val cur = latestIssues.firstOrNull { it.id == dt.issueId }?.marker
                                                if (cur != null) {
                                                    val base = liveIssuePos?.second ?: cur
                                                    liveIssuePos = dt.issueId to TrunkingPoint(
                                                        base.x + (bp.x - lastBp.x),
                                                        base.y + (bp.y - lastBp.y)
                                                    )
                                                }
                                            }
                                            null -> {
                                                // Allow panning in select mode when dragging empty area
                                                offsetX += delta.x
                                                offsetY += delta.y
                                            }
                                        }
                                        lastBp = bp
                                        change.consume()
                                    }
                                    DrawingTool.ISSUE -> {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Draw crisp blueprint grid background
                val step = 22.dp.toPx()
                var gx = 0f
                while (gx < size.width) {
                    drawLine(Color(0x4094A3B8), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += step
                }
                var gy = 0f
                while (gy < size.height) {
                    drawLine(Color(0x4094A3B8), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += step
                }

                // Draw transformed blueprint image
                blueprintBitmap?.let { bmp ->
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
                        dstSize = IntSize((bmp.width * scale).roundToInt(), (bmp.height * scale).roundToInt())
                    )
                }

                // Draw saved trunking markings
                sheetMarkings.forEach { rawMk ->
                    val mk = if (liveMarking?.id == rawMk.id) liveMarking!! else rawMk
                    val stHex = proj.statuses.firstOrNull { it.id == mk.statusId }?.colorHex ?: "#22C55E"
                    val color = Color(parseHexColor(stHex)).copy(alpha = 0.72f)
                    val p0 = Offset(mk.start.x * scale + offsetX, mk.start.y * scale + offsetY)
                    val p1 = Offset(mk.end.x * scale + offsetX, mk.end.y * scale + offsetY)

                    drawLine(
                        color = color,
                        start = p0,
                        end = p1,
                        strokeWidth = max(mk.width * scale, 3f),
                        cap = StrokeCap.Round
                    )

                    if (mk.id == state.selectedMarkingId) {
                        drawLine(
                            color = Slate900,
                            start = p0,
                            end = p1,
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                        listOf(p0, p1).forEach { pt ->
                            drawCircle(Color.White, radius = 10.dp.toPx(), center = pt)
                            drawCircle(Slate900, radius = 10.dp.toPx(), center = pt, style = Stroke(width = 2.5.dp.toPx()))
                        }
                    }
                }

                // Draw active line preview
                draftLine?.let { (s, e) ->
                    val p0 = Offset(s.x * scale + offsetX, s.y * scale + offsetY)
                    val p1 = Offset(e.x * scale + offsetX, e.y * scale + offsetY)
                    drawLine(
                        color = activeStatusColor.copy(alpha = 0.78f),
                        start = p0,
                        end = p1,
                        strokeWidth = max(state.currentStrokeWidth * scale, 4f),
                        cap = StrokeCap.Round
                    )
                }

                // Draw issue pins (scale-invariant crisp teardrop badges)
                sheetIssues.forEach { iss ->
                    val pos = if (liveIssuePos?.first == iss.id) liveIssuePos!!.second else iss.marker ?: return@forEach
                    val sx = pos.x * scale + offsetX
                    val sy = pos.y * scale + offsetY
                    val isSelected = iss.id == state.selectedIssueId
                    val pinColor = Color(issueStatusColorInt(iss.status))

                    if (isSelected) {
                        drawCircle(
                            color = Rose600.copy(alpha = 0.22f),
                            radius = 22.dp.toPx(),
                            center = Offset(sx, sy - 16.dp.toPx())
                        )
                        drawCircle(
                            color = Slate900,
                            radius = 22.dp.toPx(),
                            center = Offset(sx, sy - 16.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    val r = 13.dp.toPx()
                    val pinH = 26.dp.toPx()
                    val path = Path().apply {
                        moveTo(sx, sy)
                        cubicTo(sx - r * 0.9f, sy - pinH * 0.4f, sx - r, sy - pinH * 0.8f, sx - r, sy - pinH)
                        cubicTo(sx - r, sy - pinH - r * 1.15f, sx + r, sy - pinH - r * 1.15f, sx + r, sy - pinH)
                        cubicTo(sx + r, sy - pinH * 0.8f, sx + r * 0.9f, sy - pinH * 0.4f, sx, sy)
                        close()
                    }
                    drawPath(path, color = pinColor)
                    drawPath(path, color = Color.White, style = Stroke(width = 2.dp.toPx()))

                    drawIntoCanvas { c ->
                        val native = c.nativeCanvas
                        val exclPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                            textSize = 13.sp.toPx()
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        }
                        native.drawText("!", sx, sy - pinH + 4.dp.toPx(), exclPaint)

                        val tag = iss.code.ifBlank { "ISS" }
                        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                            textSize = 9.sp.toPx()
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        }
                        val tw = tagPaint.measureText(tag) + 10.dp.toPx()
                        val th = 14.dp.toPx()
                        val tagTop = sy - pinH - r - th - 4.dp.toPx()
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
                        native.drawRoundRect(sx - tw / 2f, tagTop, sx + tw / 2f, tagTop + th, 4.dp.toPx(), 4.dp.toPx(), bgPaint)
                        native.drawText(tag, sx, tagTop + th - 3.5.dp.toPx(), tagPaint)
                    }
                }
            }

            // Empty blueprint prompt overlay
            if (activeSheet.blueprintPath.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Slate900.copy(alpha = 0.65f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SafetyOrange600.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(26.dp))
                            }
                            Text("Belum Ada Denah Sheet Ini", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text(
                                "Unggah file gambar denah (PNG, JPG) atau PDF untuk mulai menandai instalasi trunking & issue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onUploadBlueprint,
                                colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("empty_upload_blueprint_button")
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pilih File Denah")
                            }
                        }
                    }
                }
            }

            // Floating top-left zoom + blueprint pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.96f),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                    IconButton(onClick = { zoomBy(1.25f) }, modifier = Modifier.testTag("zoom_in_button")) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = Slate700, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { zoomBy(0.8f) }, modifier = Modifier.testTag("zoom_out_button")) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = Slate700, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { resetViewport() }, modifier = Modifier.testTag("zoom_reset_button")) {
                        Icon(Icons.Default.FitScreen, contentDescription = "Reset View", tint = Slate700, modifier = Modifier.size(18.dp))
                    }
                    Box(modifier = Modifier.width(1.dp).height(20.dp).background(Slate200))
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onUploadBlueprint)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("canvas_upload_blueprint_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = "Upload Denah", tint = SafetyOrange600, modifier = Modifier.size(16.dp))
                        Text("Denah", style = MaterialTheme.typography.labelLarge, color = Slate900)
                    }
                }
            }

            // Floating top-right multi-sheet selector pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.96f),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .widthIn(max = 210.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        proj.sheets.forEach { sh ->
                            val isAct = sh.id == activeSheet.id
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isAct) SafetyOrange600 else Slate100,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSwitchSheet(sh.id) }
                                    .testTag("sheet_tab_${sh.id}")
                            ) {
                                Text(
                                    sh.name,
                                    color = if (isAct) Color.White else Slate700,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .widthIn(max = 96.dp)
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Slate900,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onAddSheet)
                            .testTag("canvas_add_sheet_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.NoteAdd, contentDescription = "Add Sheet", tint = SafetyOrange400, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("+ Sheet", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Selected issue compact preview card (bottom overlay)
            if (selectedIssue != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.97f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, Rose600.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .widthIn(max = 320.dp)
                        .clickable { onOpenIssueEditor(selectedIssue.id, null) }
                        .testTag("issue_preview_card")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(6.dp), color = Slate900) {
                                    Text(
                                        selectedIssue.code,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(issueStatusColorInt(selectedIssue.status)).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        selectedIssue.status,
                                        color = Color(issueStatusColorInt(selectedIssue.status)),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("Detail ↗", color = Rose600, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(selectedIssue.title.ifBlank { "(Tanpa Judul)" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("📍 ${selectedIssue.area}", style = MaterialTheme.typography.bodySmall, color = Slate500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (selectedIssue.description.isNotBlank()) {
                            Text(selectedIssue.description, style = MaterialTheme.typography.bodySmall, color = Slate700, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Contextual taskbar for selected trunking line
        if (selectedMarking != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Garis:", color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelSmall)
                    proj.statuses.forEach { st ->
                        val isCur = st.id == selectedMarking.statusId
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(parseHexColor(st.colorHex)))
                                .clickable { onChangeSelectedStatus(st.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCur) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Slate800)
                            .padding(horizontal = 4.dp)
                    ) {
                        IconButton(onClick = { onChangeSelectedWidth(-4f) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Kurangi Lebar", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text("${selectedMarking.width.toInt()}px", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        IconButton(onClick = { onChangeSelectedWidth(4f) }) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah Lebar", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopySelected) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Slate200, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCutSelected) {
                        Icon(Icons.Default.ContentCut, contentDescription = "Cut", tint = Color(0xFFFCD34D), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteSelected) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Red600, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onSelectMarking(null) }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Slate400, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Contextual taskbar for selected issue marker
        if (selectedIssue != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(issueStatusColorInt(selectedIssue.status))))
                    Text(selectedIssue.code, color = Color.White, style = MaterialTheme.typography.labelSmall)
                    Text(
                        selectedIssue.title.ifBlank { selectedIssue.area },
                        color = Slate300,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SafetyOrange600,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenIssueEditor(selectedIssue.id, null) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Edit", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Red600,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onRemoveIssuePin(selectedIssue) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.LocationOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Hapus", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = { onSelectIssuePin(null) }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Slate400, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Bottom Field Highlighter Toolbar
        Surface(
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Status color palette row + Paste button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        proj.statuses.forEach { st ->
                            val isSel = st.id == state.activeStatusId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) Slate900 else Slate50,
                                border = BorderStroke(1.dp, if (isSel) Slate900 else Slate200),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectStatus(st.id) }
                                    .testTag("status_chip_${st.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(Color(parseHexColor(st.colorHex)))
                                    )
                                    Text(
                                        st.label.replace(" completed", ""),
                                        color = if (isSel) Color.White else Slate700,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    val canPaste = state.clipboardMarking != null && state.canEditReport(rep)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (canPaste) Sky50 else Slate100,
                        border = BorderStroke(1.dp, if (canPaste) Sky600.copy(alpha = 0.4f) else Slate200),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(enabled = canPaste, onClick = onPaste)
                            .testTag("paste_marking_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentPaste,
                                contentDescription = "Paste",
                                tint = if (canPaste) Sky600 else Slate400,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                "Paste",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canPaste) Sky600 else Slate400
                            )
                        }
                    }
                }

                // Tool mode + stroke width + undo/redo + save row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Slate100) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            ToolPillButton(
                                label = "Move",
                                icon = Icons.Default.PanTool,
                                selected = state.activeTool == DrawingTool.PAN,
                                idleTint = Slate600,
                                tag = "tool_pan_button",
                                onClick = { onSetTool(DrawingTool.PAN) }
                            )
                            ToolPillButton(
                                label = "Line",
                                icon = Icons.Default.HorizontalRule,
                                selected = state.activeTool == DrawingTool.LINE,
                                idleTint = Slate600,
                                tag = "tool_line_button",
                                onClick = { onSetTool(DrawingTool.LINE) }
                            )
                            ToolPillButton(
                                label = "Issue",
                                icon = Icons.Default.Warning,
                                selected = state.activeTool == DrawingTool.ISSUE,
                                idleTint = Rose700,
                                tag = "tool_issue_button",
                                onClick = { onSetTool(DrawingTool.ISSUE) }
                            )
                            ToolPillButton(
                                label = "Select",
                                icon = Icons.Default.TouchApp,
                                selected = state.activeTool == DrawingTool.SELECT,
                                idleTint = Slate600,
                                tag = "tool_select_button",
                                onClick = { onSetTool(DrawingTool.SELECT) }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate100,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onCycleStrokeWidth)
                            .testTag("stroke_width_button")
                    ) {
                        Text(
                            "${state.currentStrokeWidth.toInt()}px",
                            style = MaterialTheme.typography.labelSmall,
                            color = Slate800,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                        )
                    }

                    val canUndo = state.canEditReport(rep) && (state.undoStackSize > 0 || sheetMarkings.isNotEmpty())
                    val canRedo = state.canEditReport(rep) && state.redoStackSize > 0
                    Surface(shape = RoundedCornerShape(12.dp), color = Slate100) {
                        IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("undo_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) Slate800 else Slate300,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = Slate100) {
                        IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("redo_button")) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) Slate800 else Slate300,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onSave,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("save_progress_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolPillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    idleTint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Slate900 else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) Color.White else idleTint, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else idleTint)
        }
    }
}

private fun isPointNearLine(pt: TrunkingPoint, mk: TrunkingMarking): Boolean {
    val threshold = max(18f, mk.width * 0.9f)
    val a = mk.start
    val b = mk.end
    val dx = b.x - a.x
    val dy = b.y - a.y
    val l2 = dx * dx + dy * dy
    val t = if (l2 == 0f) 0f else (((pt.x - a.x) * dx + (pt.y - a.y) * dy) / l2).coerceIn(0f, 1f)
    val projX = a.x + t * dx
    val projY = a.y + t * dy
    return hypot(pt.x - projX, pt.y - projY) <= threshold
}

private fun findIssueNear(pt: TrunkingPoint, issues: List<IssueItem>, scale: Float): IssueItem? {
    val hitRadius = 28f / max(scale, 0.35f)
    val centerOffset = 18f / max(scale, 0.35f)
    return issues.lastOrNull { iss ->
        val m = iss.marker ?: return@lastOrNull false
        hypot(pt.x - m.x, pt.y - (m.y - centerOffset)) <= hitRadius ||
            hypot(pt.x - m.x, pt.y - m.y) <= hitRadius
    }
}
