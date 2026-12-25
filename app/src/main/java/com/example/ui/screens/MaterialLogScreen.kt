package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.todayIsoDate
import com.example.firebase.MaterialLogDoc
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Rose600
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky800
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900

@Composable
fun MaterialLogScreen(
    selectedDate: String,
    isAdmin: Boolean,
    lockedVendorName: String,
    allLogsForDate: List<MaterialLogDoc>,
    knownVendors: List<String>,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onAddMaterial: () -> Unit,
    onEditMaterial: (MaterialLogDoc) -> Unit,
    onDeleteMaterial: (MaterialLogDoc) -> Unit,
    onExportCsv: () -> Unit,
    onPreviewPdf: () -> Unit,
    onExportPdf: () -> Unit
) {
    var vendorFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val vendors = remember(allLogsForDate, knownVendors) {
        (knownVendors + allLogsForDate.map { it.vendorName }).filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(allLogsForDate, vendorFilter, searchQuery, isAdmin) {
        val q = searchQuery.trim().lowercase()
        allLogsForDate.filter { item ->
            val matchVendor = !isAdmin || vendorFilter == "ALL" || item.vendorName == vendorFilter
            val matchQuery = q.isBlank() ||
                item.materialName.lowercase().contains(q) ||
                item.takenBy.lowercase().contains(q) ||
                item.zone.lowercase().contains(q) ||
                item.vendorName.lowercase().contains(q)
            matchVendor && matchQuery
        }
    }

    val totalEntries = filtered.size
    val uniqueMaterials = filtered.map { it.materialName.lowercase().trim() }.distinct().size
    val uniqueVendors = filtered.map { it.vendorName.lowercase().trim() }.filter { it.isNotBlank() }.distinct().size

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
                    selectedDate = selectedDate,
                    isToday = selectedDate == todayIsoDate(),
                    onPrevDay = { onShiftDate(-1) },
                    onNextDay = { onShiftDate(1) },
                    onToday = onJumpToday,
                    onPreview = onPreviewPdf,
                    onExportPdf = onExportPdf
                )
            }

            // Locked vendor notice for PIC Subkon
            if (!isAdmin && lockedVendorName.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Emerald100,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Mode Vendor: $lockedVendorName (hanya menampilkan & mencatat pengambilan milik Anda)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Emerald700,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // KPI strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaterialKpiCard("Total Ambil", totalEntries.toString(), Slate900, Slate200)
                    MaterialKpiCard("Jenis Item", uniqueMaterials.toString(), SafetyOrange700, SafetyOrange100)
                    MaterialKpiCard("Vendor", uniqueVendors.toString(), Sky800, Sky100)
                }
            }

            // Action row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddMaterial,
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_material_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Catat Material", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Slate200),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = Emerald700
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_material_csv_button")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV Excel")
                    }
                }
            }

            // Search + Vendor Filter (Admin)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari material, PIC, zona...", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Slate500) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("material_search_input")
                    )
                    if (isAdmin && vendors.size > 1) {
                        FilterDropdownChip(
                            label = if (vendorFilter == "ALL") "Semua Vendor" else vendorFilter,
                            options = listOf("ALL" to "Semua Vendor") + vendors.map { it to it },
                            selectedValue = vendorFilter,
                            onSelect = { vendorFilter = it },
                            tag = "material_vendor_filter",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = Slate400, modifier = Modifier.size(36.dp))
                            Text(
                                "Belum ada pengambilan material pada $selectedDate",
                                style = MaterialTheme.typography.titleSmall,
                                color = Slate900
                            )
                            Text(
                                "Catat material yang diambil dari gudang secara ringkas: nama material, qty, satuan, zona kerja, dan nama pengambil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    MaterialLogCard(
                        item = item,
                        onEdit = { onEditMaterial(item) },
                        onDelete = { onDeleteMaterial(item) }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun MaterialKpiCard(
    label: String,
    value: String,
    accent: Color,
    tintBg: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.widthIn(min = 96.dp)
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
private fun MaterialLogCard(
    item: MaterialLogDoc,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedQty = if (item.quantity == item.quantity.toLong().toDouble()) {
        item.quantity.toLong().toString()
    } else {
        item.quantity.toString()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Slate200),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("material_card_${item.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(Emerald600)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.materialName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            item.vendorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = SafetyOrange100) {
                        Text(
                            "$formattedQty ${item.unit}",
                            color = SafetyOrange700,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (item.projectName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Business, contentDescription = null, tint = Slate500, modifier = Modifier.size(13.dp))
                            Text(
                                "Project: ${item.projectName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate700,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Slate500, modifier = Modifier.size(13.dp))
                            Text(
                                "Zona: ${item.zone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate700,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Slate500, modifier = Modifier.size(13.dp))
                            Text(
                                item.takenBy,
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate900,
                                fontWeight = FontWeight.Medium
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.date, style = MaterialTheme.typography.labelSmall, color = Slate500)
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_material_${item.id}")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Material", tint = Slate600, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_material_${item.id}")) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus Material", tint = Rose600, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
