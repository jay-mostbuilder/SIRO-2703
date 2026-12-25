package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceStatuses
import com.example.data.SubkonAttendance
import com.example.data.todayIsoDate
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber500
import com.example.ui.theme.Amber800
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose50
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky600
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

@Composable
fun SubkonAttendanceScreen(
    state: SiroUiState,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onVendorFilterChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onAddAttendance: () -> Unit,
    onCopyYesterday: () -> Unit,
    onEditAttendance: (String) -> Unit,
    onQuickCheckOut: (String) -> Unit,
    onQuickStatusChange: (String, String) -> Unit,
    onDeleteAttendance: (SubkonAttendance) -> Unit,
    onPreviewReport: () -> Unit,
    onExportReport: () -> Unit
) {
    val dateItems = state.dateAttendances
    val vendors = remember(dateItems, state.knownSubkonVendors) {
        (state.knownSubkonVendors + dateItems.map { it.vendorName }).filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(dateItems, state.attendanceVendorFilter, state.attendanceStatusFilter) {
        dateItems.filter { item ->
            val matchVendor = state.attendanceVendorFilter == "ALL" || item.vendorName == state.attendanceVendorFilter
            val matchStatus = state.attendanceStatusFilter == "ALL" || item.status == state.attendanceStatusFilter
            matchVendor && matchStatus
        }
    }

    val totalCount = dateItems.size
    val presentCount = dateItems.count { it.status == AttendanceStatuses.PRESENT }
    val overtimeCount = dateItems.count { it.status == AttendanceStatuses.OVERTIME }
    val permitSickCount = dateItems.count { it.status == AttendanceStatuses.PERMIT || it.status == AttendanceStatuses.SICK }
    val absentCount = dateItems.count { it.status == AttendanceStatuses.ABSENT }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Date Navigator Bar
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

            // 5 Summary KPI Cards
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttendanceKpiCard("Total", totalCount.toString(), Slate900, Slate200)
                    AttendanceKpiCard("Hadir", presentCount.toString(), Emerald700, Emerald100)
                    AttendanceKpiCard("Lembur", overtimeCount.toString(), Sky800, Sky100)
                    AttendanceKpiCard("Izin/Sakit", permitSickCount.toString(), Amber800, Amber100)
                    AttendanceKpiCard("Alpha", absentCount.toString(), Rose700, Rose100)
                }
            }

            // Action Buttons Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddAttendance,
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_attendance_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Absen Pekerja", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onCopyYesterday,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Slate200),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Slate900),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("copy_yesterday_roster_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin Kemarin", maxLines = 1)
                    }
                }
            }

            // Filter Row (Vendor & Status)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterDropdownChip(
                        label = if (state.attendanceVendorFilter == "ALL") "Semua Vendor" else state.attendanceVendorFilter,
                        options = listOf("ALL" to "Semua Vendor") + vendors.map { it to it },
                        selectedValue = state.attendanceVendorFilter,
                        onSelect = onVendorFilterChange,
                        tag = "attendance_vendor_filter",
                        modifier = Modifier.weight(1f)
                    )
                    FilterDropdownChip(
                        label = if (state.attendanceStatusFilter == "ALL") "Semua Status" else state.attendanceStatusFilter,
                        options = listOf("ALL" to "Semua Status") + AttendanceStatuses.ALL.map { it to it },
                        selectedValue = state.attendanceStatusFilter,
                        onSelect = onStatusFilterChange,
                        tag = "attendance_status_filter",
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
                            Icon(Icons.Default.Badge, contentDescription = null, tint = Slate400, modifier = Modifier.size(36.dp))
                            Text(
                                "Belum ada absensi subkon pada tanggal ${state.subkonDate}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Slate900
                            )
                            Text(
                                "Tekan \"+ Absen Pekerja\" untuk input manual atau \"Salin Kemarin\" untuk duplikasi roster hari sebelumnya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    AttendanceCard(
                        item = item,
                        fallbackProjectName = state.activeProject?.name.orEmpty(),
                        onEdit = { onEditAttendance(item.id) },
                        onCheckOut = { onQuickCheckOut(item.id) },
                        onQuickStatus = { status -> onQuickStatusChange(item.id, status) },
                        onDelete = { onDeleteAttendance(item) }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
internal fun SubkonDateNavigator(
    selectedDate: String,
    isToday: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit,
    onPreview: () -> Unit,
    onExportPdf: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevDay, modifier = Modifier.testTag("subkon_prev_date_button")) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Hari Sebelumnya", tint = Slate700)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(selectedDate, style = MaterialTheme.typography.titleSmall, color = Slate900, fontWeight = FontWeight.Bold)
                        Text(if (isToday) "Hari Ini" else "Arsip Tanggal", style = MaterialTheme.typography.labelSmall, color = if (isToday) SafetyOrange600 else Slate500)
                    }
                    IconButton(onClick = onNextDay, modifier = Modifier.testTag("subkon_next_date_button")) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Hari Berikutnya", tint = Slate700)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!isToday) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Slate100,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onToday)
                                .testTag("subkon_today_button")
                        ) {
                            Text(
                                "Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate900,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(onClick = onPreview, modifier = Modifier.testTag("subkon_preview_button")) {
                        Icon(Icons.Default.Visibility, contentDescription = "Preview Laporan Subkon", tint = Slate700, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onExportPdf, modifier = Modifier.testTag("subkon_export_pdf_button")) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF Laporan Subkon", tint = SafetyOrange600, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceKpiCard(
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
internal fun FilterDropdownChip(
    label: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Slate200),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { expanded = true }
                .testTag(tag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Slate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text,
                            fontWeight = if (value == selectedValue) FontWeight.Bold else FontWeight.Normal,
                            color = if (value == selectedValue) SafetyOrange600 else Slate900
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun AttendanceCard(
    item: SubkonAttendance,
    fallbackProjectName: String,
    onEdit: () -> Unit,
    onCheckOut: () -> Unit,
    onQuickStatus: (String) -> Unit,
    onDelete: () -> Unit
) {
    val displayProject = item.projectName.ifBlank { fallbackProjectName }
    val (stBg, stFg, stAccent) = attendanceBadgeColors(item.status)
    var statusMenuExpanded by remember { mutableStateOf(false) }
    val showCheckOutAction = item.checkOutTime.isBlank() &&
        (item.status == AttendanceStatuses.PRESENT || item.status == AttendanceStatuses.OVERTIME)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attendance_card_${item.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(stAccent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.workerName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            item.vendorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = stBg,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { statusMenuExpanded = true }
                                .testTag("attendance_status_chip_${item.id}")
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
                            AttendanceStatuses.ALL.forEach { st ->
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

                // Project Name & Work Zone
                if (displayProject.isNotBlank() || item.zone.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (displayProject.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Business, contentDescription = null, tint = Slate500, modifier = Modifier.size(13.dp))
                                Text(
                                    "Project: $displayProject",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Slate700,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.zone.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Slate500, modifier = Modifier.size(13.dp))
                                Text(
                                    "Zona Kerja: ${item.zone}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Slate700,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Meta Pills (Role, Shift, APD)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaPill(item.role, Slate100, Slate700)
                    MetaPill(item.shift, Sky100, Sky800)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (item.apdChecked) Emerald100 else Rose50
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                if (item.apdChecked) Icons.Default.VerifiedUser else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (item.apdChecked) Emerald700 else Rose600,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                if (item.apdChecked) "APD OK" else "APD Cek",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.apdChecked) Emerald700 else Rose700
                            )
                        }
                    }
                }

                if (item.notes.isNotBlank()) {
                    Text(
                        item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom row: Times + Check-out + Edit/Delete
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Emerald600, modifier = Modifier.size(14.dp))
                            Text(
                                "In: ${item.checkInTime.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate900
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(
                                if (item.checkOutTime.isNotBlank()) Icons.Default.CheckCircle else Icons.Default.Logout,
                                contentDescription = null,
                                tint = if (item.checkOutTime.isNotBlank()) Sky600 else Slate400,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "Out: ${item.checkOutTime.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate700
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showCheckOutAction) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Emerald100,
                                border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onCheckOut)
                                    .testTag("checkout_button_${item.id}")
                            ) {
                                Text(
                                    "Check-Out",
                                    color = Emerald700,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_attendance_${item.id}")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Absensi", tint = Slate600, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_attendance_${item.id}")) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus Absensi", tint = Rose600, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MetaPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

private fun attendanceBadgeColors(status: String): Triple<Color, Color, Color> = when (status) {
    AttendanceStatuses.PRESENT -> Triple(Emerald100, Emerald700, Emerald600)
    AttendanceStatuses.OVERTIME -> Triple(Sky100, Sky800, Sky600)
    AttendanceStatuses.PERMIT, AttendanceStatuses.SICK -> Triple(Amber100, Amber800, Amber500)
    AttendanceStatuses.ABSENT -> Triple(Rose100, Rose700, Rose600)
    else -> Triple(Slate100, Slate700, Slate500)
}
