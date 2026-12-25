package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.firebase.MediaStorageConfig
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

@Composable
fun CloudinarySettingsCard(
    config: MediaStorageConfig,
    onSave: (cloudName: String, uploadPreset: String, folder: String) -> Unit
) {
    var cloudName by remember { mutableStateOf(config.cloudName) }
    var uploadPreset by remember { mutableStateOf(config.uploadPreset) }
    var folder by remember { mutableStateOf(config.folder.ifBlank { "siro2703" }) }

    LaunchedEffect(config.cloudName, config.uploadPreset, config.folder) {
        if (config.cloudName.isNotBlank()) cloudName = config.cloudName
        if (config.uploadPreset.isNotBlank()) uploadPreset = config.uploadPreset
        if (config.folder.isNotBlank()) folder = config.folder
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = SafetyOrange600)
                    Column {
                        Text(
                            "Penyimpanan Foto & Denah (Gratis)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900
                        )
                        Text(
                            "Cloudinary unsigned preset — sinkron otomatis ke APK & Web",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (config.isConfigured) Emerald100 else SafetyOrange100
                ) {
                    Text(
                        if (config.isConfigured) "Aktif" else "Belum Diatur",
                        color = if (config.isConfigured) Emerald700 else SafetyOrange700,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = cloudName,
                onValueChange = { cloudName = it },
                label = { Text("Cloud Name") },
                placeholder = { Text("cth: dxyz123abc") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("cloudinary_cloud_name_input")
            )

            OutlinedTextField(
                value = uploadPreset,
                onValueChange = { uploadPreset = it },
                label = { Text("Unsigned Upload Preset") },
                placeholder = { Text("cth: siro2703_unsigned") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("cloudinary_preset_input")
            )

            OutlinedTextField(
                value = folder,
                onValueChange = { folder = it },
                label = { Text("Folder (opsional)") },
                placeholder = { Text("siro2703") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("cloudinary_folder_input")
            )

            Button(
                onClick = { onSave(cloudName.trim(), uploadPreset.trim(), folder.trim().ifBlank { "siro2703" }) },
                colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("cloudinary_save_button")
            ) {
                Text("Simpan Pengaturan Cloudinary")
            }
        }
    }
}
