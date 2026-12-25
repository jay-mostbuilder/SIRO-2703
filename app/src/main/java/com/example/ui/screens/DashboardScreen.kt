package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Upload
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
import com.example.data.DailyReport
import com.example.data.ReportStatuses
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber800
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Red100
import com.example.ui.theme.Red600
import com.example.ui.theme.Red800
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange50
import com.example.ui.theme.SafetyOrange600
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

@Composable
fun DashboardScreen(
    state: SiroUiState,
    onSelectProject: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onAddSheet: () -> Unit,
    onUploadBlueprint: () -> Unit,
    onNewReport: () -> Unit,
    onOpenReport: (String) -> Unit,
    onDeleteReport: (DailyReport) -> Unit
) {
    val activeProj = state.activeProject
    val activeSheet = activeProj?.activeSheet
    val projReports = state.projectReports
    val projIssueCount = state.projectIssues.size
    var projDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Project & Quick Blueprint Upload Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "ACTIVE PROJECT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate400,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Slate50,
                                    border = BorderStroke(1.dp, Slate200),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { projDropdownExpanded = true }
                                        .testTag("active_project_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            activeProj?.name ?: "No Project",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Slate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Slate600)
                                    }
                                }
                                DropdownMenu(
                                    expanded = projDropdownExpanded,
                                    onDismissRequest = { projDropdownExpanded = false }
                                ) {
                                    state.projects.forEach { proj ->
                                        DropdownMenuItem(
                                            text = { Text(proj.name, style = MaterialTheme.typography.bodyMedium) },
                                            onClick = {
                                                projDropdownExpanded = false
                                                onSelectProject(proj.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate100,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenAdmin)
                                .testTag("quick_setup_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Slate700, modifier = Modifier.size(16.dp))
                                Text("Setup", style = MaterialTheme.typography.labelLarge, color = Slate900)
                            }
                        }
                    }

                    HorizontalDivider(color = Slate100)

                    // Direct Upload Denah Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SafetyOrange50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DENAH / LAYOUT AKTIF", style = MaterialTheme.typography.labelSmall, color = Slate400)
                            val hasBp = activeSheet?.blueprintPath?.isNotBlank() == true
                            Text(
                                text = if (hasBp) {
                                    "${activeSheet.name}: ${activeSheet.blueprintName}"
                                } else {
                                    "${activeSheet?.name ?: "Sheet 1"}: Belum ada denah — unggah PDF/Gambar"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasBp) Emerald700 else Amber800,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate900,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onAddSheet)
                                .testTag("dashboard_add_sheet_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.NoteAdd, contentDescription = null, tint = SafetyOrange400, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("+ Sheet", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate100,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier
                                .weight(1.3f)
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onUploadBlueprint)
                                .testTag("dashboard_upload_blueprint_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (activeSheet?.blueprintPath?.isNotBlank() == true) "Ganti Denah" else "Upload Denah",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Slate900
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily Progress Logs", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    Text(
                        "Tap report untuk menandai jalur trunking & mencatat issue",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onNewReport,
                    colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("new_report_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Report", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Empty state or Report list
        if (projReports.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Slate300),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No daily reports yet", style = MaterialTheme.typography.titleSmall, color = Slate700)
                        Text(
                            "Tap \"+ New Report\" to begin daily trunking progress tracking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }
            }
        } else {
            items(projReports, key = { it.id }) { rep ->
                ReportSummaryCard(
                    report = rep,
                    issueCount = projIssueCount,
                    onClick = { onOpenReport(rep.id) },
                    onDelete = { onDeleteReport(rep) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportSummaryCard(
    report: DailyReport,
    issueCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeBg, badgeFg) = when (report.status) {
        ReportStatuses.APPROVED -> Emerald100 to Emerald700
        ReportStatuses.SUBMITTED -> Sky100 to Sky800
        ReportStatuses.REVISION_REQUESTED -> Red100 to Red800
        else -> Amber100 to Amber800
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("report_card_${report.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(report.date, style = MaterialTheme.typography.labelSmall, color = Slate900)
                    Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                        Text(
                            report.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    report.zone,
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    report.notes.ifBlank { "No notes added" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text("Routes: ${report.markings.size}", style = MaterialTheme.typography.labelSmall, color = Slate600)
                    Text("Photos: ${report.photos.size}", style = MaterialTheme.typography.labelSmall, color = Slate600)
                    Text("Issues: $issueCount", style = MaterialTheme.typography.labelSmall, color = Slate600)
                    if (report.activities.isNotEmpty()) {
                        Text("Tasks: ${report.activities.size}", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_report_${report.id}")) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus Laporan", tint = Slate400, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Slate100),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Slate600,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
