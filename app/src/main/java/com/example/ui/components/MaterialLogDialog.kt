package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.firebase.MATERIAL_UNITS
import com.example.firebase.MaterialLogDoc
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900

@Composable
fun MaterialLogEditorDialog(
    initial: MaterialLogDoc,
    isExisting: Boolean,
    isVendorLocked: Boolean,
    knownVendors: List<String>,
    knownProjectNames: List<String>,
    knownZones: List<String>,
    onDismiss: () -> Unit,
    onSave: (MaterialLogDoc) -> String?
) {
    var date by remember(initial) { mutableStateOf(initial.date) }
    var projectName by remember(initial) { mutableStateOf(initial.projectName) }
    var zone by remember(initial) { mutableStateOf(initial.zone) }
    var vendorName by remember(initial) { mutableStateOf(initial.vendorName) }
    var materialName by remember(initial) { mutableStateOf(initial.materialName) }
    var quantityText by remember(initial) {
        mutableStateOf(
            if (initial.quantity == initial.quantity.toLong().toDouble()) {
                initial.quantity.toLong().toString()
            } else {
                initial.quantity.toString()
            }
        )
    }
    var unit by remember(initial) { mutableStateOf(initial.unit.ifBlank { "pcs" }) }
    var takenBy by remember(initial) { mutableStateOf(initial.takenBy) }
    var notes by remember(initial) { mutableStateOf(initial.notes) }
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
                            if (isExisting) "Edit Pengambilan Material" else "Catat Material dari Gudang",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Pencatatan cepat & sederhana",
                            style = MaterialTheme.typography.labelSmall,
                            color = Slate200
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = materialName,
                        onValueChange = { materialName = it },
                        label = { Text("Nama Material *") },
                        placeholder = { Text("cth: Kabel NYY 4x16, Tray 300x100, Pipa Conduit") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("material_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { v ->
                                quantityText = v.filter { it.isDigit() || it == '.' }
                            },
                            label = { Text("Jumlah (Qty) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("material_qty_input")
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Satuan *") },
                            placeholder = { Text("pcs / btg / m") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("material_unit_input")
                        )
                    }

                    // Quick Unit chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MATERIAL_UNITS.forEach { u ->
                            val selected = unit.equals(u, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) SafetyOrange100 else Slate100,
                                border = BorderStroke(1.dp, if (selected) SafetyOrange600 else Slate200),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { unit = u }
                            ) {
                                Text(
                                    u,
                                    color = if (selected) SafetyOrange700 else Slate700,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = vendorName,
                        onValueChange = { if (!isVendorLocked) vendorName = it },
                        readOnly = isVendorLocked,
                        label = { Text(if (isVendorLocked) "Vendor (Terkunci sesuai Akun)" else "Nama Vendor / Subkon *") },
                        trailingIcon = if (isVendorLocked) {
                            { Icon(Icons.Default.Lock, contentDescription = "Terkunci", tint = Slate500) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("material_vendor_input")
                    )

                    if (!isVendorLocked && knownVendors.isNotEmpty()) {
                        SimpleSuggestionRow(knownVendors, vendorName) { vendorName = it }
                    }

                    OutlinedTextField(
                        value = takenBy,
                        onValueChange = { takenBy = it },
                        label = { Text("Diambil Oleh (Nama PIC) *") },
                        placeholder = { Text("cth: Budi Santoso") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("material_taken_by_input")
                    )

                    OutlinedTextField(
                        value = projectName,
                        onValueChange = { projectName = it },
                        label = { Text("Nama Project") },
                        placeholder = { Text("cth: JKT-04 MEP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("material_project_input")
                    )

                    if (knownProjectNames.isNotEmpty()) {
                        SimpleSuggestionRow(knownProjectNames, projectName) { projectName = it }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = zone,
                            onValueChange = { zone = it },
                            label = { Text("Zona Kerja *") },
                            placeholder = { Text("cth: Data Hall A1") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f).testTag("material_zone_input")
                        )
                        OutlinedTextField(
                            value = date,
                            onValueChange = { date = it },
                            label = { Text("Tanggal") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("material_date_input")
                        )
                    }

                    if (knownZones.isNotEmpty()) {
                        SimpleSuggestionRow(knownZones, zone) { zone = it }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan Singkat (Opsional)") },
                        placeholder = { Text("cth: No. SJ / kebutuhan instalasi") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("material_notes_input")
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
                        onClick = {
                            val qty = quantityText.toDoubleOrNull() ?: 0.0
                            val draft = initial.copy(
                                date = date.trim(),
                                projectName = projectName.trim(),
                                zone = zone.trim(),
                                vendorName = vendorName.trim(),
                                materialName = materialName.trim(),
                                quantity = qty,
                                unit = unit.trim(),
                                takenBy = takenBy.trim(),
                                notes = notes.trim()
                            )
                            errorMsg = onSave(draft)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        modifier = Modifier.height(48.dp).testTag("save_material_button")
                    ) {
                        Text("Simpan Material")
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleSuggestionRow(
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
