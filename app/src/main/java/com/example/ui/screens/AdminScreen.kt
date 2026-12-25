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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BlueprintSheet
import com.example.data.UserRole
import com.example.data.parseHexColor
import com.example.ui.theme.Amber800
import com.example.ui.theme.Emerald700
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange50
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.viewmodel.SiroUiState

private val PRESET_STATUS_COLORS = listOf(
    "#0EA5E9", "#EAB308", "#3B82F6", "#22C55E",
    "#EF4444", "#F97316", "#A855F7", "#14B8A6", "#64748B"
)

@Composable
fun AdminScreen(
    state: SiroUiState,
    onDone: () -> Unit,
    onCreateProject: (String) -> Unit,
    onSwitchSheet: (String) -> Unit,
    onAddSheet: () -> Unit,
    onDeleteSheet: (BlueprintSheet) -> Unit,
    onUploadBlueprint: () -> Unit,
    onAddStatus: (String, String) -> Unit,
    onRemoveStatus: (String) -> Unit,
    onResetStatuses: () -> Unit,
    onSetupPin: (UserRole) -> Unit,
    cloudAdminContent: (@Composable () -> Unit)? = null
) {
    val proj = state.activeProject ?: return
    val activeSheet = proj.activeSheet
    var newProjName by remember { mutableStateOf("") }
    var newStatusLabel by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf(PRESET_STATUS_COLORS.first()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Project Administrator Setup", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    Text("Kelola proyek, sheet denah, kode warna, dan PIN", style = MaterialTheme.typography.bodySmall, color = Slate500)
                }
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("admin_done_button")
                ) {
                    Text("Done")
                }
            }
        }

        if (cloudAdminContent != null) {
            item {
                cloudAdminContent()
            }
        }

        // 1. Create New Project
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Create New Project", style = MaterialTheme.typography.titleSmall, color = Slate900)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newProjName,
                            onValueChange = { newProjName = it },
                            placeholder = { Text("Contoh: JKT-05 Data Hall B Trunking", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("admin_new_project_input")
                        )
                        Button(
                            onClick = {
                                if (newProjName.isNotBlank()) {
                                    onCreateProject(newProjName)
                                    newProjName = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_create_project_button")
                        ) {
                            Text("Create")
                        }
                    }
                }
            }
        }

        // 2. Project Drawing / Layout Sheets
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
                            Text("2. Project Drawing / Layout Sheets", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Kelola beberapa sheet denah (PDF atau PNG/JPG).", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        Button(
                            onClick = onAddSheet,
                            colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.NoteAdd, contentDescription = null, tint = SafetyOrange400, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Sheet", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    proj.sheets.forEach { sh ->
                        val isCur = sh.id == activeSheet.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCur) SafetyOrange50 else Slate50,
                            border = BorderStroke(1.dp, if (isCur) SafetyOrange600.copy(alpha = 0.5f) else Slate200),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchSheet(sh.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(sh.name, style = MaterialTheme.typography.labelLarge, color = Slate900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (isCur) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = SafetyOrange600) {
                                                Text("Aktif", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    Text(sh.blueprintName, style = MaterialTheme.typography.bodySmall, color = Slate500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (proj.sheets.size > 1) {
                                    IconButton(onClick = { onDeleteSheet(sh) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Sheet", tint = Slate400, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Slate50,
                        border = BorderStroke(1.5.dp, Slate300),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onUploadBlueprint)
                            .testTag("admin_upload_blueprint_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(26.dp))
                            Text("Upload / Ganti Denah untuk Sheet Aktif", style = MaterialTheme.typography.labelLarge, color = Slate900)
                            Text("Sheet Aktif: ${activeSheet.name} (${activeSheet.blueprintName})", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                    }
                }
            }
        }

        // 3. Work Status Color Legend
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
                            Text("3. Work Status Color Legend", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Kustomisasi kategori progres & warna garis", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        TextButton(onClick = onResetStatuses) {
                            Text("Reset Default", color = SafetyOrange600, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    proj.statuses.forEach { st ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color(parseHexColor(st.colorHex))))
                                    Text(st.label, style = MaterialTheme.typography.bodyMedium, color = Slate900)
                                }
                                if (proj.statuses.size > 1) {
                                    IconButton(onClick = { onRemoveStatus(st.id) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus Status", tint = Slate400, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Preset swatch selector
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRESET_STATUS_COLORS.forEach { hex ->
                            val isSel = hex == selectedColorHex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(parseHexColor(hex)))
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newStatusLabel,
                            onValueChange = { newStatusLabel = it },
                            placeholder = { Text("Status baru (mis. Firestop completed)", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (newStatusLabel.isNotBlank()) {
                                    onAddStatus(newStatusLabel, selectedColorHex)
                                    newStatusLabel = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        // 4. Security PIN Settings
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
                            Text("4. Pengamanan PIN 6 Digit", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Akses keamanan peran Supervisor & Project Admin.", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(SafetyOrange50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = SafetyOrange600, modifier = Modifier.size(18.dp))
                        }
                    }

                    PinSettingRow(
                        title = "Supervisor",
                        isSet = state.settings.supervisorPin.isNotBlank(),
                        onClick = { onSetupPin(UserRole.SUPERVISOR) }
                    )
                    PinSettingRow(
                        title = "Project Admin",
                        isSet = state.settings.adminPin.isNotBlank(),
                        onClick = { onSetupPin(UserRole.ADMIN) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PinSettingRow(title: String, isSet: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = Slate900)
                Text(
                    if (isSet) "Aktif (••••••)" else "Belum disetting",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSet) Emerald700 else Amber800
                )
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = Slate900),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Atur PIN", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
