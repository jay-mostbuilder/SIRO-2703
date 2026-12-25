package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ActivityStatuses
import com.example.data.SubkonActivity
import com.example.data.todayIsoDate
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose50
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky800
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.viewmodel.SiroUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun SubkonActivityScreen(
    state: SiroUiState,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onVendorFilterChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onAddActivity: () -> Unit,
    onEditActivity: (String) -> Unit,
    onQuickStatusChange: (String, String) -> Unit,
    onDeleteActivity: (SubkonActivity) -> Unit,
    onPreviewReport: () -> Unit,
    onExportReport: () -> Unit
) {
    val dateItems = state.dateActivities
    val vendors = remember(dateItems, state.knownSubkonVendors) {
        (state.knownSubkonVendors + dateItems.map { it.vendorName }).filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(dateItems, state.activityVendorFilter, state.activityStatusFilter) {
        dateItems.filter { item ->
            val matchVendor = state.activityVendorFilter == "ALL" || item.vendorName == state.activityVendorFilter
            val matchStatus = state.activityStatusFilter == "ALL" || item.status == state.activityStatusFilter
            matchVendor && matchStatus
        }
    }

    val totalCount = dateItems.size
    val completedCount = dateItems.count { it.status == ActivityStatuses.COMPLETED }
    val inProgressCount = dateItems.count { it.status == ActivityStatuses.IN_PROGRESS }
    val blockedCount = dateItems.count { it.status == ActivityStatuses.BLOCKED }
    val avgProgress = if (dateItems.isNotEmpty()) dateItems.map { it.progressPercent }.average().roundToInt() else 0

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SubkonDateNavigator(
                    selectedDate = state.subkonDate,
                    isToday = state.subkonDate == todayIsoDate(),
                    onPrevDay = { onShiftDate(-1) },
                    onNextDay = { onShiftDate(1) },
                    onToday = onJumpToday,
                    onPreview = onPreviewReport,
                    onExportPdf = onExportReport
                )
            }

            // 5 KPI Cards
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActivityKpiCard("Total", totalCount.toString(), Slate900, Slate200)
                    ActivityKpiCard("Completed", completedCount.toString(), Emerald700, Emerald100)
                    ActivityKpiCard("Progress", inProgressCount.toString(), SafetyOrange700, SafetyOrange100)
                    ActivityKpiCard("Blocked", blockedCount.toString(), Rose700, Rose100)
                    ActivityKpiCard("Avg %", "$avgProgress%", Sky800, Sky100)
                }
            }

            // Primary Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddActivity,
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_activity_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Activity", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onPreviewReport,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Slate200),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Slate900),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("activity_preview_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview")
                    }
                    OutlinedButton(
                        onClick = onExportReport,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Slate200),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = SafetyOrange700),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("activity_export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                }
            }

            // Filters
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterDropdownChip(
                        label = if (state.activityVendorFilter == "ALL") "Semua Vendor" else state.activityVendorFilter,
                        options = listOf("ALL" to "Semua Vendor") + vendors.map { it to it },
                        selectedValue = state.activityVendorFilter,
                        onSelect = onVendorFilterChange,
                        tag = "activity_vendor_filter",
                        modifier = Modifier.weight(1f)
                    )
                    FilterDropdownChip(
                        label = if (state.activityStatusFilter == "ALL") "Semua Status" else state.activityStatusFilter,
                        options = listOf("ALL" to "Semua Status") + ActivityStatuses.ALL.map { it to it },
                        selectedValue = state.activityStatusFilter,
                        onSelect = onStatusFilterChange,
                        tag = "activity_status_filter",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Assignment, contentDescription = null, tint = Slate400, modifier = Modifier.size(36.dp))
                            Text(
                                "Belum ada activity report subkon pada ${state.subkonDate}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Slate900
                            )
                            Text(
                                "Catat pekerjaan Mekanikal, Elektrikal, HVAC, atau ICT lengkap dengan nama project, zona kerja, progress %, PTW, manpower, dan foto bukti.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    ActivityReportCard(
                        item = item,
                        fallbackProjectName = state.activeProject?.name.orEmpty(),
                        onEdit = { onEditActivity(item.id) },
                        onQuickStatus = { status -> onQuickStatusChange(item.id, status) },
                        onDelete = { onDeleteActivity(item) }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun ActivityKpiCard(
    label: String,
    value: String,
    accent: Color,
    tintBg: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.widthIn(min = 84.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Surface(shape = RoundedCornerShape(50), color = tintBg) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = Slate900, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ActivityReportCard(
    item: SubkonActivity,
    fallbackProjectName: String,
    onEdit: () -> Unit,
    onQuickStatus: (String) -> Unit,
    onDelete: () -> Unit
) {
    val displayProject = item.projectName.ifBlank { fallbackProjectName }
    val (stBg, stFg, stAccent) = activityBadgeColors(item.status)
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top badges + Status dropdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.category.isNotBlank()) {
                        MetaPill(item.category, SafetyOrange100, SafetyOrange700)
                    }
                    MetaPill(item.shift, Sky100, Sky800)
                    if (item.permitNumber.isNotBlank()) {
                        MetaPill(item.permitNumber, Slate100, Slate700)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = stBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { statusMenuExpanded = true }
                            .testTag("activity_status_chip_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(item.status, color = stFg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = stFg, modifier = Modifier.size(14.dp))
                        }
                    }
                    DropdownMenu(expanded = statusMenuExpanded, onDismissRequest = { statusMenuExpanded = false }) {
                        ActivityStatuses.ALL.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st) },
                                onClick = {
                                    statusMenuExpanded = false
                                    onQuickStatus(st)
                                }
                            )
                        }
                    }
                }
            }

            // Title & Vendor
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.activityTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    item.vendorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Slate600
                )
            }

            // Project Name, Work Zone & Manpower info
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (displayProject.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = Slate500, modifier = Modifier.size(15.dp))
                        Text(
                            "Project: $displayProject",
                            style = MaterialTheme.typography.labelMedium,
                            color = Slate700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Slate500, modifier = Modifier.size(15.dp))
                        Text(
                            "Zona: ${item.zone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = Slate500, modifier = Modifier.size(15.dp))
                        Text("${item.manpowerCount} Org", style = MaterialTheme.typography.labelMedium, color = Slate900)
                    }
                }
            }

            // Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Progress", style = MaterialTheme.typography.labelSmall, color = Slate500)
                    Text("${item.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = stAccent, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { item.progressPercent.coerceIn(0, 100) / 100f },
                    color = stAccent,
                    trackColor = Slate100,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            // Target vs Actual
            if (item.targetOutput.isNotBlank() || item.actualOutput.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Target", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            Text(item.targetOutput.ifBlank { "-" }, style = MaterialTheme.typography.labelLarge, color = Slate900)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aktual", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            Text(item.actualOutput.ifBlank { "-" }, style = MaterialTheme.typography.labelLarge, color = Emerald700)
                        }
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
            }

            // Blocker Callout
            if (item.blockers.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Rose50,
                    border = BorderStroke(1.dp, Rose100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.ReportProblem, contentDescription = null, tint = Rose600, modifier = Modifier.size(16.dp))
                        Column {
                            Text("Kendala / Blocker", style = MaterialTheme.typography.labelSmall, color = Rose700, fontWeight = FontWeight.Bold)
                            Text(item.blockers, style = MaterialTheme.typography.bodySmall, color = Rose700)
                        }
                    }
                }
            }

            // Photo evidence strip
            if (item.photos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.photos.forEach { photo ->
                        Column(modifier = Modifier.width(104.dp)) {
                            AsyncImage(
                                model = File(photo.filePath),
                                contentDescription = photo.caption.ifBlank { "Foto aktivitas subkon" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(104.dp, 76.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Slate100)
                            )
                            if (photo.caption.isNotBlank()) {
                                Text(
                                    photo.caption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Slate600,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Oleh: ${item.reportedBy}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate500
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_activity_${item.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Activity", tint = Slate600, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_activity_${item.id}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus Activity", tint = Rose600, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun activityBadgeColors(status: String): Triple<Color, Color, Color> = when (status) {
    ActivityStatuses.COMPLETED -> Triple(Emerald100, Emerald700, Emerald600)
    ActivityStatuses.IN_PROGRESS -> Triple(SafetyOrange100, SafetyOrange700, SafetyOrange600)
    ActivityStatuses.BLOCKED -> Triple(Rose100, Rose700, Rose600)
    else -> Triple(Slate100, Slate700, Slate500)
}
