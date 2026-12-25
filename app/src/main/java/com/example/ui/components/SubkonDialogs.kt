package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.ActivityStatuses
import com.example.data.AttendanceStatuses
import com.example.data.SUBKON_ROLES
import com.example.data.SubkonActivity
import com.example.data.SubkonAttendance
import com.example.data.SubkonShifts
import com.example.data.currentTimeStamp
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AttendanceEditorDialog(
    draft: SubkonAttendance,
    isExisting: Boolean,
    knownVendors: List<String>,
    knownProjectNames: List<String>,
    knownZones: List<String>,
    lockedVendorName: String = "",
    onUpdateDraft: ((SubkonAttendance) -> SubkonAttendance) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> String?
) {
    val isVendorLocked = lockedVendorName.isNotBlank()
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            if (isExisting) "Edit Absensi Subkon" else "Absen Pekerja Baru",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(draft.date, style = MaterialTheme.typography.labelSmall, color = Slate200)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                // Form body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = draft.projectName,
                        onValueChange = { v -> onUpdateDraft { it.copy(projectName = v) } },
                        label = { Text("Nama Project") },
                        placeholder = { Text("cth: JKT-04 MEP Retrofit") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("attendance_project_name_input")
                    )

                    if (knownProjectNames.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownProjectNames,
                            selectedItem = draft.projectName,
                            onSelect = { proj -> onUpdateDraft { it.copy(projectName = proj) } }
                        )
                    }

                    OutlinedTextField(
                        value = draft.workerName,
                        onValueChange = { v -> onUpdateDraft { it.copy(workerName = v) } },
                        label = { Text("Nama Pekerja *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("attendance_worker_name_input")
                    )

                    OutlinedTextField(
                        value = if (isVendorLocked) lockedVendorName else draft.vendorName,
                        onValueChange = { v -> if (!isVendorLocked) onUpdateDraft { it.copy(vendorName = v) } },
                        readOnly = isVendorLocked,
                        label = { Text(if (isVendorLocked) "Vendor (Terkunci sesuai Akun)" else "Nama Subkon / Vendor *") },
                        trailingIcon = if (isVendorLocked) {
                            { Icon(Icons.Default.Lock, contentDescription = "Terkunci", tint = Slate500) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("attendance_vendor_name_input")
                    )

                    if (!isVendorLocked && knownVendors.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownVendors,
                            selectedItem = draft.vendorName,
                            onSelect = { vendor -> onUpdateDraft { it.copy(vendorName = vendor) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LabeledDropdown(
                            label = "Role / Posisi",
                            selected = draft.role,
                            options = SUBKON_ROLES,
                            onSelect = { role -> onUpdateDraft { it.copy(role = role) } },
                            modifier = Modifier.weight(1f)
                        )
                        LabeledDropdown(
                            label = "Shift",
                            selected = draft.shift,
                            options = SubkonShifts.ALL,
                            onSelect = { sh -> onUpdateDraft { it.copy(shift = sh) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = draft.zone,
                        onValueChange = { v -> onUpdateDraft { it.copy(zone = v) } },
                        label = { Text("Zona Kerja *") },
                        placeholder = { Text("cth: Data Hall A1, Power Room LVMDP, Chiller Yard") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("attendance_zone_input")
                    )

                    if (knownZones.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownZones,
                            selectedItem = draft.zone,
                            onSelect = { z -> onUpdateDraft { it.copy(zone = z) } }
                        )
                    }

                    // Status Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Status Kehadiran", style = MaterialTheme.typography.labelLarge, color = Slate700)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AttendanceStatuses.ALL.forEach { st ->
                                val selected = draft.status == st
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) SafetyOrange600 else Slate100,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onUpdateDraft { it.copy(status = st) } }
                                        .testTag("attendance_dialog_status_$st")
                                ) {
                                    Text(
                                        st,
                                        color = if (selected) Color.White else Slate700,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Check-In & Check-Out times with quick "Sekarang"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draft.checkInTime,
                            onValueChange = { v -> onUpdateDraft { it.copy(checkInTime = v) } },
                            label = { Text("Jam Masuk") },
                            placeholder = { Text("07:45") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { onUpdateDraft { it.copy(checkInTime = currentTimeStamp()) } }) {
                                    Icon(Icons.Default.Schedule, contentDescription = "Set Waktu Sekarang", tint = SafetyOrange600, modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.checkOutTime,
                            onValueChange = { v -> onUpdateDraft { it.copy(checkOutTime = v) } },
                            label = { Text("Jam Pulang") },
                            placeholder = { Text("17:00") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { onUpdateDraft { it.copy(checkOutTime = currentTimeStamp()) } }) {
                                    Icon(Icons.Default.Schedule, contentDescription = "Set Waktu Sekarang", tint = Emerald600, modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // APD Lengkap Switch
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("APD Lengkap (K3)", style = MaterialTheme.typography.titleSmall, color = Slate900)
                                Text("Helm, rompi reflektif, safety shoes, ID badge DC", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            }
                            Switch(
                                checked = draft.apdChecked,
                                onCheckedChange = { checked -> onUpdateDraft { it.copy(apdChecked = checked) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Emerald600),
                                modifier = Modifier.testTag("attendance_apd_switch")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = { v -> onUpdateDraft { it.copy(notes = v) } },
                        label = { Text("Catatan (Opsional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = Rose700, style = MaterialTheme.typography.labelMedium)
                    }
                }

                HorizontalDivider(color = Slate200)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal", color = Slate600) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { errorMsg = onSave() },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        modifier = Modifier.height(48.dp).testTag("save_attendance_button")
                    ) {
                        Text("Simpan Absensi")
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityEditorDialog(
    draft: SubkonActivity,
    isExisting: Boolean,
    knownVendors: List<String>,
    knownProjectNames: List<String>,
    knownZones: List<String>,
    knownCategories: List<String>,
    lockedVendorName: String = "",
    onUpdateDraft: ((SubkonActivity) -> SubkonActivity) -> Unit,
    onCapturePhoto: () -> Unit,
    onPickPhotos: () -> Unit,
    onUpdatePhotoCaption: (String, String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> String?
) {
    val isVendorLocked = lockedVendorName.isNotBlank()
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 800.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            if (isExisting) "Edit Activity Report" else "Activity Report Subkon Baru",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(draft.date, style = MaterialTheme.typography.labelSmall, color = Slate200)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                // Scrollable form
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = draft.projectName,
                        onValueChange = { v -> onUpdateDraft { it.copy(projectName = v) } },
                        label = { Text("Nama Project") },
                        placeholder = { Text("cth: JKT-04 MEP Retrofit") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("activity_project_name_input")
                    )

                    if (knownProjectNames.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownProjectNames,
                            selectedItem = draft.projectName,
                            onSelect = { proj -> onUpdateDraft { it.copy(projectName = proj) } }
                        )
                    }

                    OutlinedTextField(
                        value = draft.activityTitle,
                        onValueChange = { v -> onUpdateDraft { it.copy(activityTitle = v) } },
                        label = { Text("Judul Activity / Pekerjaan *") },
                        placeholder = { Text("cth: Instalasi Panel LVMDP / Piping Chiller") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("activity_title_input")
                    )

                    OutlinedTextField(
                        value = if (isVendorLocked) lockedVendorName else draft.vendorName,
                        onValueChange = { v -> if (!isVendorLocked) onUpdateDraft { it.copy(vendorName = v) } },
                        readOnly = isVendorLocked,
                        label = { Text(if (isVendorLocked) "Vendor (Terkunci sesuai Akun)" else "Nama Subkon / Vendor *") },
                        trailingIcon = if (isVendorLocked) {
                            { Icon(Icons.Default.Lock, contentDescription = "Terkunci", tint = Slate500) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("activity_vendor_input")
                    )

                    if (!isVendorLocked && knownVendors.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownVendors,
                            selectedItem = draft.vendorName,
                            onSelect = { vendor -> onUpdateDraft { it.copy(vendorName = vendor) } }
                        )
                    }

                    // Custom editable job category (supports Mechanical, Electrical, Plumbing, ICT, etc.)
                    OutlinedTextField(
                        value = draft.category,
                        onValueChange = { v -> onUpdateDraft { it.copy(category = v) } },
                        label = { Text("Kategori Pekerjaan (Kustom) *") },
                        placeholder = { Text("cth: Mekanikal, Elektrikal, HVAC, Plumbing, ICT") },
                        supportingText = { Text("Ketik bebas atau pilih saran di bawah", style = MaterialTheme.typography.labelSmall, color = Slate500) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("activity_category_input")
                    )

                    if (knownCategories.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownCategories,
                            selectedItem = draft.category,
                            onSelect = { cat -> onUpdateDraft { it.copy(category = cat) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LabeledDropdown(
                            label = "Shift",
                            selected = draft.shift,
                            options = SubkonShifts.ALL,
                            onSelect = { sh -> onUpdateDraft { it.copy(shift = sh) } },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.permitNumber,
                            onValueChange = { v -> onUpdateDraft { it.copy(permitNumber = v) } },
                            label = { Text("No. PTW / Permit") },
                            placeholder = { Text("PTW-DC-...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.zone,
                            onValueChange = { v -> onUpdateDraft { it.copy(zone = v) } },
                            label = { Text("Zona Kerja *") },
                            placeholder = { Text("cth: Power Room, Chiller Yard") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("activity_zone_input")
                        )
                        OutlinedTextField(
                            value = draft.manpowerCount.toString(),
                            onValueChange = { v ->
                                val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                                onUpdateDraft { it.copy(manpowerCount = parsed) }
                            },
                            label = { Text("Manpower") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    if (knownZones.isNotEmpty()) {
                        QuickSuggestionChipRow(
                            items = knownZones,
                            selectedItem = draft.zone,
                            onSelect = { z -> onUpdateDraft { it.copy(zone = z) } }
                        )
                    }

                    // Status chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Status Pekerjaan", style = MaterialTheme.typography.labelLarge, color = Slate700)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ActivityStatuses.ALL.forEach { st ->
                                val selected = draft.status == st
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) SafetyOrange600 else Slate100,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            onUpdateDraft {
                                                it.copy(
                                                    status = st,
                                                    progressPercent = if (st == ActivityStatuses.COMPLETED) 100 else it.progressPercent
                                                )
                                            }
                                        }
                                        .testTag("activity_dialog_status_$st")
                                ) {
                                    Text(
                                        st,
                                        color = if (selected) Color.White else Slate700,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Progress slider
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Progress Pekerjaan", style = MaterialTheme.typography.labelLarge, color = Slate700)
                                Text("${draft.progressPercent}%", style = MaterialTheme.typography.titleSmall, color = SafetyOrange600, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = draft.progressPercent.toFloat(),
                                onValueChange = { value ->
                                    onUpdateDraft { it.copy(progressPercent = value.roundToInt()) }
                                },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SafetyOrange600,
                                    activeTrackColor = SafetyOrange600
                                ),
                                modifier = Modifier.testTag("activity_progress_slider")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.targetOutput,
                            onValueChange = { v -> onUpdateDraft { it.copy(targetOutput = v) } },
                            label = { Text("Target Output") },
                            placeholder = { Text("cth: 48 mtr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.actualOutput,
                            onValueChange = { v -> onUpdateDraft { it.copy(actualOutput = v) } },
                            label = { Text("Aktual Output") },
                            placeholder = { Text("cth: 36 mtr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = { v -> onUpdateDraft { it.copy(description = v) } },
                        label = { Text("Deskripsi Pekerjaan") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = draft.blockers,
                        onValueChange = { v -> onUpdateDraft { it.copy(blockers = v) } },
                        label = { Text("Kendala / Blocker (Opsional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Photo Evidence Attachments
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Foto Dokumentasi (${draft.photos.size})", style = MaterialTheme.typography.labelLarge, color = Slate700)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onCapturePhoto,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("activity_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kamera")
                            }
                            OutlinedButton(
                                onClick = onPickPhotos,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("activity_gallery_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Galeri")
                            }
                        }

                        draft.photos.forEach { photo ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Slate50,
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AsyncImage(
                                        model = File(photo.filePath),
                                        contentDescription = photo.caption.ifBlank { "Foto bukti" },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Slate100)
                                    )
                                    OutlinedTextField(
                                        value = photo.caption,
                                        onValueChange = { cap -> onUpdatePhotoCaption(photo.id, cap) },
                                        label = { Text("Caption") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onRemovePhoto(photo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Foto", tint = Rose600)
                                    }
                                }
                            }
                        }
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = Rose700, style = MaterialTheme.typography.labelMedium)
                    }
                }

                HorizontalDivider(color = Slate200)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal", color = Slate600) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { errorMsg = onSave() },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        modifier = Modifier.height(48.dp).testTag("save_activity_button")
                    ) {
                        Text("Simpan Activity")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSuggestionChipRow(
    items: List<String>,
    selectedItem: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { entry ->
            val selected = selectedItem.equals(entry, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) SafetyOrange100 else Slate100,
                border = BorderStroke(1.dp, if (selected) SafetyOrange600 else Slate200),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelect(entry) }
            ) {
                Text(
                    entry,
                    color = if (selected) SafetyOrange700 else Slate700,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LabeledDropdown(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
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
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Slate500)
                    Text(
                        selected,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Slate500)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    }
                )
            }
        }
    }
}
