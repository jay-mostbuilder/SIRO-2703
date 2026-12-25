package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.ISSUE_CATEGORIES
import com.example.data.IssueItem
import com.example.data.IssueSeverities
import com.example.data.IssueStatuses
import com.example.data.todayIsoDate
import com.example.ui.screens.CompactFilterDropdown
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber800
import com.example.ui.theme.Red600
import com.example.ui.theme.Rose50
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange50
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.viewmodel.ConfirmDialogState
import com.example.viewmodel.PendingPdfImport
import com.example.viewmodel.PendingPinAuth
import java.io.File

@Composable
fun ConfirmDialog(
    state: ConfirmDialogState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 10.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Amber100), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Amber800, modifier = Modifier.size(18.dp))
                    }
                    Text(state.title, style = MaterialTheme.typography.titleSmall, color = Slate900)
                }
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = Slate600)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = Red600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("confirm_dialog_yes")
                    ) {
                        Text("Ya, Lanjutkan")
                    }
                }
            }
        }
    }
}

@Composable
fun AddSheetDialog(
    nextSheetNumber: Int,
    onPickFile: ((Uri) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (String, Uri?) -> Unit
) {
    var name by remember { mutableStateOf("Sheet $nextSheetNumber") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 10.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Slate900), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.NoteAdd, contentDescription = null, tint = SafetyOrange400, modifier = Modifier.size(16.dp))
                        }
                        Text("Tambah Sheet Denah Baru", style = MaterialTheme.typography.titleSmall, color = Slate900)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Slate400)
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Sheet / Lantai / Zona *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onPickFile { pickedUri = it } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (pickedUri != null) "File dipilih ✓" else "Pilih File Denah (Opsional sekarang)",
                        color = Slate900
                    )
                }
                Text(
                    "Jika dikosongkan, sheet kosong akan dibuat dan denah dapat diunggah kapan saja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = { onCreate(name, pickedUri) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Buat Sheet")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewReportDialog(
    allActivities: List<String>,
    onAddCustomActivity: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (date: String, zone: String, activities: List<String>, notes: String, vendor: String, workers: String) -> Unit
) {
    var date by remember { mutableStateOf(todayIsoDate()) }
    var zone by remember { mutableStateOf("Data Hall - Trunking Area") }
    var notes by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var workers by remember { mutableStateOf("") }
    var customAct by remember { mutableStateOf("") }
    var showOptional by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Buat Laporan Harian Baru", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Slate400)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Tanggal") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = zone,
                        onValueChange = { zone = it },
                        label = { Text("Work Area / Zone") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                }

                HorizontalDivider(color = Slate100)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pekerjaan Hari Ini", style = MaterialTheme.typography.labelLarge, color = Slate700)
                    Surface(shape = RoundedCornerShape(50), color = SafetyOrange50) {
                        Text("${selected.size} dipilih", style = MaterialTheme.typography.labelSmall, color = SafetyOrange700, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allActivities.forEach { act ->
                        val isSel = selected.contains(act)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) SafetyOrange600 else Slate50,
                            border = BorderStroke(1.dp, if (isSel) SafetyOrange600 else Slate200),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { if (isSel) selected.remove(act) else selected.add(act) }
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
                        value = customAct,
                        onValueChange = { customAct = it },
                        placeholder = { Text("Tambah pekerjaan lainnya...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val v = customAct.trim()
                            if (v.isNotEmpty()) {
                                onAddCustomActivity(v)
                                if (!selected.contains(v)) selected.add(v)
                                customAct = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+ Tambah")
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Singkat (Opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(shape = RoundedCornerShape(12.dp), color = Slate50, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable { showOptional = !showOptional },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Detail Tambahan (Vendor & Pekerja)", style = MaterialTheme.typography.labelLarge, color = Slate600)
                            Icon(if (showOptional) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = Slate600)
                        }
                        if (showOptional) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = vendor,
                                    onValueChange = { vendor = it },
                                    label = { Text("Vendor / Subkon") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.3f)
                                )
                                OutlinedTextField(
                                    value = workers,
                                    onValueChange = { workers = it },
                                    label = { Text("Pekerja") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = { onCreate(date, zone, selected.toList(), notes, vendor, workers) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("confirm_create_report_button")
                    ) {
                        Text("Buat Laporan")
                    }
                }
            }
        }
    }
}

@Composable
fun IssueEditorDialog(
    draft: IssueItem,
    isExisting: Boolean,
    sheetName: String,
    onUpdateDraft: ((IssueItem) -> IssueItem) -> Unit,
    onCapturePhoto: () -> Unit,
    onPickPhotos: () -> Unit,
    onUpdatePhotoCaption: (String, String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> String?
) {
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showClassification by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Rose600) {
                            Text(draft.code, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        Text(
                            if (isExisting) "Edit Issue" else "Catat Issue Baru",
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Slate400)
                    }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = Slate50, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.title,
                            onValueChange = { v -> onUpdateDraft { it.copy(title = v) }; errorMsg = null },
                            label = { Text("Judul Issue *") },
                            placeholder = { Text("Contoh: Clash jalur trunking dengan pipa sprinkler", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("issue_title_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.area,
                                onValueChange = { v -> onUpdateDraft { it.copy(area = v) } },
                                label = { Text("Area / Lokasi *") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            Column(modifier = Modifier.weight(0.9f)) {
                                Text("STATUS", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                Spacer(Modifier.height(4.dp))
                                CompactFilterDropdown(
                                    label = draft.status,
                                    options = IssueStatuses.ALL,
                                    optionLabel = { it },
                                    onSelect = { st -> onUpdateDraft { it.copy(status = st) } },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.description,
                            onValueChange = { v -> onUpdateDraft { it.copy(description = v) }; errorMsg = null },
                            label = { Text("Deskripsi Permasalahan *") },
                            minLines = 2,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("issue_desc_input")
                        )
                        OutlinedTextField(
                            value = draft.solution,
                            onValueChange = { v -> onUpdateDraft { it.copy(solution = v) } },
                            label = { Text("Rekomendasi Solusi / Tindak Lanjut") },
                            minLines = 2,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Sheet: $sheetName", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            Text(
                                if (draft.marker != null) "📍 Pin (${draft.marker.x.toInt()}, ${draft.marker.y.toInt()})" else "Tanpa Pin Lokasi",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draft.marker != null) Rose700 else Slate500
                            )
                        }
                    }
                }

                // Photographic Attachments
                Surface(shape = RoundedCornerShape(14.dp), color = Slate50, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Foto Dokumentasi Issue", style = MaterialTheme.typography.labelLarge, color = Slate900)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Rose600,
                                    modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onCapturePhoto)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Camera", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Slate900,
                                    modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onPickPhotos)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Gallery", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (draft.photos.isEmpty()) {
                            Text("Belum ada foto bukti issue.", style = MaterialTheme.typography.bodySmall, color = Slate400, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        } else {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                draft.photos.forEachIndexed { idx, ph ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, Slate200), modifier = Modifier.width(140.dp)) {
                                        Column {
                                            Box(modifier = Modifier.fillMaxWidth().height(92.dp).background(Slate900)) {
                                                AsyncImage(model = File(ph.filePath), contentDescription = "Bukti #${idx + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Red600,
                                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).minimumInteractiveComponentSize().clickable { onRemovePhoto(ph.id) }
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color.White, modifier = Modifier.padding(4.dp).size(12.dp))
                                                }
                                            }
                                            OutlinedTextField(
                                                value = ph.caption,
                                                onValueChange = { onUpdatePhotoCaption(ph.id, it) },
                                                placeholder = { Text("Keterangan...", style = MaterialTheme.typography.labelSmall) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.fillMaxWidth().padding(4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Expandable Classification & History
                Surface(shape = RoundedCornerShape(12.dp), color = Slate50, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable { showClassification = !showClassification },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Detail Klasifikasi & Riwayat (Opsional)", style = MaterialTheme.typography.labelLarge, color = Slate600)
                            Icon(if (showClassification) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = Slate600)
                        }
                        if (showClassification) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = draft.date,
                                    onValueChange = { v -> onUpdateDraft { it.copy(date = v) } },
                                    label = { Text("Tanggal") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = draft.reportedBy,
                                    onValueChange = { v -> onUpdateDraft { it.copy(reportedBy = v) } },
                                    label = { Text("Dilaporkan Oleh") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1.2f)) {
                                    Text("KATEGORI", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    CompactFilterDropdown(
                                        label = draft.category,
                                        options = ISSUE_CATEGORIES,
                                        optionLabel = { it },
                                        onSelect = { c -> onUpdateDraft { it.copy(category = c) } },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Column(modifier = Modifier.weight(0.8f)) {
                                    Text("SEVERITY", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    CompactFilterDropdown(
                                        label = draft.severity,
                                        options = IssueSeverities.ALL,
                                        optionLabel = { it },
                                        onSelect = { s -> onUpdateDraft { it.copy(severity = s) } },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = draft.notes,
                                onValueChange = { v -> onUpdateDraft { it.copy(notes = v) } },
                                label = { Text("Catatan Tambahan") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (draft.history.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("RIWAYAT STATUS", style = MaterialTheme.typography.labelSmall, color = Slate400)
                                    draft.history.forEach { h ->
                                        Text("• ${h.time} [${h.actor}]: ${h.note}", style = MaterialTheme.typography.bodySmall, color = Slate600)
                                    }
                                }
                            }
                        }
                    }
                }

                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = Red600, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = { errorMsg = onSave() },
                        colors = ButtonDefaults.buttonColors(containerColor = Rose600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("save_issue_button")
                    ) {
                        Text("Simpan Issue")
                    }
                }
            }
        }
    }
}

@Composable
fun PinAuthDialog(
    auth: PendingPinAuth,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> String?
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 10.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Slate900), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = SafetyOrange400, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(
                            if (auth.isSetup || auth.isAdminEdit) "Atur PIN 6 Digit — ${auth.targetRole.displayName}" else "Login ${auth.targetRole.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900
                        )
                        Text(
                            when {
                                auth.isAdminEdit -> "Masukkan kode keamanan 6 digit baru."
                                auth.isSetup -> "PIN belum disetting. Buat PIN 6 digit baru."
                                else -> "Masukkan PIN 6 digit untuk akses peran ini."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }

                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; errorMsg = null } },
                    label = { Text(if (auth.isSetup || auth.isAdminEdit) "PIN Baru (6 Angka)" else "PIN (6 Angka)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pin_code_input")
                )

                if (auth.isSetup || auth.isAdminEdit) {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { confirmPin = it; errorMsg = null } },
                        label = { Text("Konfirmasi PIN 6 Digit") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("pin_confirm_input")
                    )
                }

                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = Red600, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = { errorMsg = onSubmit(pin, confirmPin) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("pin_submit_button")
                    ) {
                        Text(if (auth.isSetup || auth.isAdminEdit) "Simpan PIN" else "Masuk")
                    }
                }
            }
        }
    }
}

@Composable
fun PdfPagePickerDialog(
    pending: PendingPdfImport,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var pageText by remember { mutableStateOf("1") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 10.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Pilih Halaman Denah PDF", style = MaterialTheme.typography.titleSmall, color = Slate900)
                Text(
                    "File \"${pending.fileName}\" memiliki ${pending.pageCount} halaman. Pilih nomor halaman (1 – ${pending.pageCount}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
                OutlinedTextField(
                    value = pageText,
                    onValueChange = { if (it.all(Char::isDigit)) pageText = it },
                    label = { Text("Nomor Halaman") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Batal", color = Slate700)
                    }
                    Button(
                        onClick = { onConfirm((pageText.toIntOrNull() ?: 1).coerceIn(1, pending.pageCount)) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Impor")
                    }
                }
            }
        }
    }
}

@Composable
fun PrintPreviewFullScreenDialog(
    title: String,
    isLoading: Boolean,
    pages: List<Bitmap>,
    currentIndex: Int,
    onStep: (Int) -> Unit,
    onSave: () -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Slate950)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (pages.isEmpty()) "Menyiapkan pratinjau..." else "Halaman ${currentIndex + 1} dari ${pages.size}",
                        color = Slate400,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup Preview", tint = Slate200)
                }
            }

            // Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = SafetyOrange400)
                        Text("Merender halaman laporan terpadu...", color = Slate200, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    val bmp = pages.getOrNull(currentIndex)
                    if (bmp != null && !bmp.isRecycled) {
                        Surface(shape = RoundedCornerShape(10.dp), color = Color.White, shadowElevation = 12.dp) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Preview page ${currentIndex + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Text("Gagal memuat pratinjau.", color = Slate400)
                    }
                }
            }

            // Bottom bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onStep(-1) },
                        enabled = currentIndex > 0,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = if (currentIndex > 0) Color.White else Slate600)
                        Text("Prev", color = if (currentIndex > 0) Color.White else Slate600)
                    }
                    OutlinedButton(
                        onClick = { onStep(1) },
                        enabled = currentIndex < pages.size - 1,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Next", color = if (currentIndex < pages.size - 1) Color.White else Slate600)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = if (currentIndex < pages.size - 1) Color.White else Slate600)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onDismiss(); onSave() },
                        colors = ButtonDefaults.buttonColors(containerColor = Slate800),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                    Button(
                        onClick = { onDismiss(); onPrint() },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print")
                    }
                }
            }
        }
    }
}
