package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DailyReport
import com.example.data.ExportFormat
import com.example.data.ExportOrientation
import com.example.data.ExportPaperSize
import com.example.data.IssueItem
import com.example.data.IssueSeverities
import com.example.data.IssueStatuses
import com.example.data.PhotoEvidence
import com.example.data.ReportStatuses
import com.example.data.UserRole
import com.example.data.parseHexColor
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber800
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Red100
import com.example.ui.theme.Red600
import com.example.ui.theme.Red800
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose50
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange50
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky800
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.viewmodel.SiroUiState
import java.io.File

// =============================================================================
// TAB B: SITE PHOTOS EVIDENCE
// =============================================================================
@Composable
fun PhotosTabContent(
    state: SiroUiState,
    onCaptureCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onUpdateCaption: (String, String) -> Unit,
    onDeletePhoto: (String) -> Unit
) {
    val rep = state.activeReport ?: return
    val editable = state.canEditReport(rep)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Site Installation Photos", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Lampiran foto dokumentasi lapangan (rasio asli terjaga)", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                    }
                    if (editable) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onCaptureCamera,
                                colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("photos_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera")
                            }
                            Button(
                                onClick = onPickGallery,
                                colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("photos_gallery_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }
                        }
                    }
                }
            }
        }

        if (rep.photos.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No photos attached yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate400,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            }
        } else {
            items(rep.photos, key = { it.id }) { ph ->
                val idx = rep.photos.indexOf(ph) + 1
                PhotoEvidenceCard(
                    photo = ph,
                    index = idx,
                    editable = editable,
                    onUpdateCaption = { onUpdateCaption(ph.id, it) },
                    onDelete = { onDeletePhoto(ph.id) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PhotoEvidenceCard(
    photo: PhotoEvidence,
    index: Int,
    editable: Boolean,
    onUpdateCaption: (String) -> Unit,
    onDelete: () -> Unit
) {
    var caption by remember(photo.id, photo.caption) { mutableStateOf(photo.caption) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 260.dp)
                    .background(Slate900),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = File(photo.filePath),
                    contentDescription = "Site evidence #$index",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                )
                if (editable) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Red600.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onDelete)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Hapus Foto",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(16.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Photo #$index • ${photo.timestamp}", style = MaterialTheme.typography.labelSmall, color = Slate400)
                OutlinedTextField(
                    value = caption,
                    onValueChange = {
                        caption = it
                        onUpdateCaption(it)
                    },
                    enabled = editable,
                    placeholder = { Text("Add location / installation caption...", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// =============================================================================
// TAB C: PROJECT ISSUES & RESOLUTION REGISTER
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IssuesTabContent(
    state: SiroUiState,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onSeverityFilterChange: (String) -> Unit,
    onAddIssue: () -> Unit,
    onEditIssue: (String) -> Unit,
    onQuickStatusChange: (String, String) -> Unit,
    onJumpToDrawing: (IssueItem) -> Unit,
    onDeleteIssue: (IssueItem) -> Unit,
    onSwitchToPlacePin: () -> Unit,
    onPreviewReport: () -> Unit
) {
    val projIssues = state.projectIssues
    val filtered = remember(projIssues, state.issueSearchQuery, state.issueFilterStatus, state.issueFilterSeverity) {
        val q = state.issueSearchQuery.trim().lowercase()
        projIssues.filter { iss ->
            if (state.issueFilterStatus != "ALL" && iss.status != state.issueFilterStatus) return@filter false
            if (state.issueFilterSeverity != "ALL" && iss.severity != state.issueFilterSeverity) return@filter false
            if (q.isNotEmpty()) {
                val hay = "${iss.code} ${iss.title} ${iss.area} ${iss.category} ${iss.date} ${iss.description}".lowercase()
                if (!hay.contains(q)) return@filter false
            }
            true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Issue & Resolution Register", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Terhubung ke denah & otomatis masuk laporan utama", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        Button(
                            onClick = onAddIssue,
                            colors = ButtonDefaults.buttonColors(containerColor = Rose600),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_issue_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Catat", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // 5 status counters
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IssueCounterChip("Total", projIssues.size, Slate900, Color.White, Modifier.weight(1f))
                        IssueCounterChip("Open", projIssues.count { it.status == IssueStatuses.OPEN }, Rose50, Rose700, Modifier.weight(1f))
                        IssueCounterChip("Prog", projIssues.count { it.status == IssueStatuses.IN_PROGRESS }, Amber100, Amber800, Modifier.weight(1f))
                        IssueCounterChip("Reslv", projIssues.count { it.status == IssueStatuses.RESOLVED }, Emerald50, Emerald700, Modifier.weight(1f))
                        IssueCounterChip("Closd", projIssues.count { it.status == IssueStatuses.CLOSED }, Slate100, Slate700, Modifier.weight(1f))
                    }

                    OutlinedTextField(
                        value = state.issueSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Cari ID, judul, area, tanggal...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("issue_search_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactFilterDropdown(
                            label = if (state.issueFilterStatus == "ALL") "Semua Status" else state.issueFilterStatus,
                            options = listOf("ALL") + IssueStatuses.ALL,
                            optionLabel = { if (it == "ALL") "Semua Status" else it },
                            onSelect = onStatusFilterChange,
                            modifier = Modifier.weight(1f)
                        )
                        CompactFilterDropdown(
                            label = if (state.issueFilterSeverity == "ALL") "Semua Severity" else state.issueFilterSeverity,
                            options = listOf("ALL") + IssueSeverities.ALL,
                            optionLabel = { if (it == "ALL") "Semua Severity" else it },
                            onSelect = onSeverityFilterChange,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Semua issue otomatis tergabung di report utama.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Slate900,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onPreviewReport)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = SafetyOrange400, modifier = Modifier.size(14.dp))
                                    Text("Preview", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Slate300),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Tidak ada issue yang sesuai filter", style = MaterialTheme.typography.titleSmall, color = Slate700)
                        Text("Gunakan alat \"Issue\" pada tab Drawing atau klik \"+ Catat\".", style = MaterialTheme.typography.bodySmall, color = Slate500)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { iss ->
                IssueCard(
                    issue = iss,
                    onQuickStatus = { onQuickStatusChange(iss.id, it) },
                    onJumpToDrawing = { onJumpToDrawing(iss) },
                    onAddPin = onSwitchToPlacePin,
                    onEdit = { onEditIssue(iss.id) },
                    onDelete = { onDeleteIssue(iss) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun IssueCounterChip(label: String, count: Int, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(12.dp), color = bg, border = BorderStroke(1.dp, Slate200.copy(alpha = 0.5f)), modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
            Text(count.toString(), style = MaterialTheme.typography.titleSmall, color = fg)
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueCard(
    issue: IssueItem,
    onQuickStatus: (String) -> Unit,
    onJumpToDrawing: () -> Unit,
    onAddPin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var statusExpanded by remember { mutableStateOf(false) }
    val (stBg, stFg) = when (issue.status) {
        IssueStatuses.CLOSED -> Slate200 to Slate700
        IssueStatuses.RESOLVED -> Emerald100 to Emerald700
        IssueStatuses.IN_PROGRESS -> Amber100 to Amber800
        else -> Rose100 to Rose700
    }
    val (sevBg, sevFg) = when (issue.severity) {
        IssueSeverities.CRITICAL -> Red600 to Color.White
        IssueSeverities.HIGH -> SafetyOrange100 to SafetyOrange700
        IssueSeverities.LOW -> Slate100 to Slate600
        else -> Sky100 to Sky800
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(shape = RoundedCornerShape(6.dp), color = Slate900) {
                            Text(issue.code, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Surface(shape = RoundedCornerShape(50), color = stBg) {
                            Text(issue.status, color = stFg, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = sevBg) {
                            Text(issue.severity, color = sevFg, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Text(issue.title, style = MaterialTheme.typography.titleSmall, color = Slate900)
                    Text("📍 ${issue.area} • ${issue.category} • ${issue.date}", style = MaterialTheme.typography.bodySmall, color = Slate500)
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { statusExpanded = true }
                    ) {
                        Text(issue.status, style = MaterialTheme.typography.labelSmall, color = Slate900, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                    DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        IssueStatuses.ALL.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st) },
                                onClick = {
                                    statusExpanded = false
                                    onQuickStatus(st)
                                }
                            )
                        }
                    }
                }
            }

            Text(issue.description, style = MaterialTheme.typography.bodyMedium, color = Slate700)

            if (issue.solution.isNotBlank()) {
                Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, border = BorderStroke(1.dp, Emerald100)) {
                    Text(
                        "Solusi: ${issue.solution}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald700,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
            }

            if (issue.photos.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    issue.photos.forEach { ph ->
                        AsyncImage(
                            model = File(ph.filePath),
                            contentDescription = "Bukti Issue",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Slate900)
                        )
                    }
                }
            }

            HorizontalDivider(color = Slate100)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { if (issue.marker != null) onJumpToDrawing() else onAddPin() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (issue.marker != null) Rose700 else Slate500,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (issue.marker != null) "Lihat di Denah" else "Tambah Pin",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (issue.marker != null) Rose700 else Slate600
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onEdit)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = Slate700, modifier = Modifier.size(15.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge, color = Slate700)
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onDelete)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Red600, modifier = Modifier.size(15.dp))
                        Text("Hapus", style = MaterialTheme.typography.labelLarge, color = Red600)
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB D: UNIFIED REPORT SUMMARY, APPROVAL & EXPORT
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryTabContent(
    state: SiroUiState,
    onUpdateMeta: ((DailyReport) -> DailyReport) -> Unit,
    onToggleActivity: (String) -> Unit,
    onAddCustomActivity: (String) -> Unit,
    onSubmitReport: () -> Unit,
    onReopenReport: () -> Unit,
    onReviewReport: (String, String) -> Unit,
    onPaperSizeChange: (ExportPaperSize) -> Unit,
    onOrientationChange: (ExportOrientation) -> Unit,
    onFormatChange: (ExportFormat) -> Unit,
    onPreview: () -> Unit,
    onExport: () -> Unit,
    onPrint: () -> Unit
) {
    val proj = state.activeProject ?: return
    val rep = state.activeReport ?: return
    val editable = state.canEditReport(rep)

    var dateVal by remember(rep.id, rep.date) { mutableStateOf(rep.date) }
    var zoneVal by remember(rep.id, rep.zone) { mutableStateOf(rep.zone) }
    var notesVal by remember(rep.id, rep.notes) { mutableStateOf(rep.notes) }
    var vendorVal by remember(rep.id, rep.vendor) { mutableStateOf(rep.vendor) }
    var workerVal by remember(rep.id, rep.workerCount) { mutableStateOf(rep.workerCount) }
    var generalIssuesVal by remember(rep.id, rep.issuesNote) { mutableStateOf(rep.issuesNote) }
    var customActivityInput by remember { mutableStateOf("") }
    var supervisorComment by remember(rep.id, rep.supervisorComment) { mutableStateOf(rep.supervisorComment) }
    var showOptionalDetails by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Daily Report Details Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Report Details", style = MaterialTheme.typography.titleSmall, color = Slate900)
                        Text(if (editable) "Editable" else "Locked (Approved)", style = MaterialTheme.typography.labelSmall, color = Slate500)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = dateVal,
                            onValueChange = {
                                dateVal = it
                                onUpdateMeta { r -> r.copy(date = it) }
                            },
                            enabled = editable,
                            label = { Text("Tanggal") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = zoneVal,
                            onValueChange = {
                                zoneVal = it
                                onUpdateMeta { r -> r.copy(zone = it) }
                            },
                            enabled = editable,
                            label = { Text("Work Area / Zone") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.3f)
                        )
                    }

                    HorizontalDivider(color = Slate100)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pekerjaan Hari Ini", style = MaterialTheme.typography.labelLarge, color = Slate700)
                        Surface(shape = RoundedCornerShape(50), color = SafetyOrange50) {
                            Text(
                                "${rep.activities.size} dipilih",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafetyOrange700,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.allWorkActivities.forEach { act ->
                            val isSel = rep.activities.contains(act)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) SafetyOrange600 else Slate50,
                                border = BorderStroke(1.dp, if (isSel) SafetyOrange600 else Slate200),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(enabled = editable) { onToggleActivity(act) }
                            ) {
                                Text(
                                    "${if (isSel) "✓" else "+"} $act",
                                    color = if (isSel) Color.White else Slate700,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customActivityInput,
                            onValueChange = { customActivityInput = it },
                            enabled = editable,
                            placeholder = { Text("Tambah pekerjaan lainnya...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (customActivityInput.isNotBlank()) {
                                    onAddCustomActivity(customActivityInput)
                                    customActivityInput = ""
                                }
                            },
                            enabled = editable,
                            colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("+ Tambah")
                        }
                    }

                    OutlinedTextField(
                        value = notesVal,
                        onValueChange = {
                            notesVal = it
                            onUpdateMeta { r -> r.copy(notes = it) }
                        },
                        enabled = editable,
                        label = { Text("Catatan Singkat (Opsional)") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Expandable optional details
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showOptionalDetails = !showOptionalDetails },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Detail Tambahan (Vendor, Pekerja, Kendala)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Slate600
                                )
                                Icon(
                                    if (showOptionalDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = Slate600
                                )
                            }
                            if (showOptionalDetails) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = vendorVal,
                                        onValueChange = {
                                            vendorVal = it
                                            onUpdateMeta { r -> r.copy(vendor = it) }
                                        },
                                        enabled = editable,
                                        label = { Text("Vendor / Subkon") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    OutlinedTextField(
                                        value = workerVal,
                                        onValueChange = {
                                            workerVal = it
                                            onUpdateMeta { r -> r.copy(workerCount = it) }
                                        },
                                        enabled = editable,
                                        label = { Text("Pekerja") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                                OutlinedTextField(
                                    value = generalIssuesVal,
                                    onValueChange = {
                                        generalIssuesVal = it
                                        onUpdateMeta { r -> r.copy(issuesNote = it) }
                                    },
                                    enabled = editable,
                                    label = { Text("Ringkasan Kendala / Issue Umum") },
                                    minLines = 2,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Progress breakdown chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        proj.statuses.forEach { st ->
                            val count = rep.markings.count { it.statusId == st.id }
                            Surface(shape = RoundedCornerShape(10.dp), color = Slate50, border = BorderStroke(1.dp, Slate200)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(parseHexColor(st.colorHex))))
                                    Text(st.label.replace(" completed", ""), style = MaterialTheme.typography.labelMedium, color = Slate700)
                                    Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = Slate900)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Workflow & Supervisor Sign-Off Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Submission & Supervisor Sign-Off", style = MaterialTheme.typography.titleSmall, color = Slate900)

                    if (state.currentRole == UserRole.TECHNICIAN) {
                        if (rep.supervisorComment.isNotBlank() && rep.status == ReportStatuses.REVISION_REQUESTED) {
                            Surface(shape = RoundedCornerShape(10.dp), color = Red100, border = BorderStroke(1.dp, Red600.copy(alpha = 0.3f))) {
                                Text("Supervisor Feedback: ${rep.supervisorComment}", style = MaterialTheme.typography.bodySmall, color = Red800, modifier = Modifier.fillMaxWidth().padding(10.dp))
                            }
                        }
                        when (rep.status) {
                            ReportStatuses.DRAFT, ReportStatuses.REVISION_REQUESTED -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = onPreview, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preview", color = Slate900)
                                    }
                                    Button(
                                        onClick = onSubmitReport,
                                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.6f).testTag("submit_report_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Submit Report")
                                    }
                                }
                            }
                            ReportStatuses.APPROVED -> {
                                Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, border = BorderStroke(1.dp, Emerald100)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Report Approved & terkunci.", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                                        OutlinedButton(onClick = onReopenReport, shape = RoundedCornerShape(10.dp)) {
                                            Text("Buka Revisi", color = Emerald700, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            else -> {
                                Surface(shape = RoundedCornerShape(12.dp), color = Sky100) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Status: ${rep.status}", style = MaterialTheme.typography.bodySmall, color = Sky800)
                                        OutlinedButton(onClick = onReopenReport, shape = RoundedCornerShape(10.dp)) {
                                            Text("Edit Ulang", color = Sky800, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = supervisorComment,
                            onValueChange = { supervisorComment = it },
                            placeholder = { Text("Catatan supervisor (opsional)...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onPreview, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview", color = Slate900, maxLines = 1)
                            }
                            Button(
                                onClick = { onReviewReport(ReportStatuses.APPROVED, supervisorComment) },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("approve_report_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve", maxLines = 1)
                            }
                            Button(
                                onClick = { onReviewReport(ReportStatuses.REVISION_REQUESTED, supervisorComment) },
                                colors = ButtonDefaults.buttonColors(containerColor = Amber800),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Revise", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Unified Export, Save & Print Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Export, Save & Print (Report Terpadu)", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Menggabungkan progres trunking & pin issue pada 1 denah utama.", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = Rose50, border = BorderStroke(1.dp, Rose100)) {
                            Text(
                                "${state.projectIssues.size} Issues",
                                style = MaterialTheme.typography.labelSmall,
                                color = Rose700,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PAPER", style = MaterialTheme.typography.labelSmall, color = Slate400)
                            Spacer(Modifier.height(4.dp))
                            CompactFilterDropdown(
                                label = state.exportPaperSize.name,
                                options = ExportPaperSize.entries,
                                optionLabel = { it.label },
                                onSelect = onPaperSizeChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("FIT", style = MaterialTheme.typography.labelSmall, color = Slate400)
                            Spacer(Modifier.height(4.dp))
                            CompactFilterDropdown(
                                label = state.exportOrientation.label,
                                options = ExportOrientation.entries,
                                optionLabel = { it.label },
                                onSelect = onOrientationChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("FORMAT", style = MaterialTheme.typography.labelSmall, color = Slate400)
                            Spacer(Modifier.height(4.dp))
                            CompactFilterDropdown(
                                label = state.exportFormat.name,
                                options = ExportFormat.entries,
                                optionLabel = { it.label },
                                onSelect = onFormatChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onPreview,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("export_preview_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Preview", color = Slate900, maxLines = 1)
                        }
                        Button(
                            onClick = onExport,
                            colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("export_save_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save", maxLines = 1)
                        }
                        Button(
                            onClick = onPrint,
                            colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("export_print_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Audit Log Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("REPORT AUDIT TRAIL", style = MaterialTheme.typography.labelSmall, color = Slate400)
                    rep.auditLog.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${entry.actor}: ${entry.action}", style = MaterialTheme.typography.bodySmall, color = Slate700, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(entry.time, style = MaterialTheme.typography.labelSmall, color = Slate400)
                        }
                        HorizontalDivider(color = Slate100)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun <T> CompactFilterDropdown(
    label: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Slate50,
            border = BorderStroke(1.dp, Slate200),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { expanded = true }
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = Slate900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(optionLabel(opt), style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    }
                )
            }
        }
    }
}
