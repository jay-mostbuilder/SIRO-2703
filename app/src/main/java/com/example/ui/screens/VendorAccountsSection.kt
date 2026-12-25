package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.firebase.AuthorizedUserDoc
import com.example.firebase.BOOTSTRAP_ADMIN_EMAIL
import com.example.firebase.CLOUD_ROLE_ADMIN
import com.example.firebase.CLOUD_ROLE_VENDOR
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange50
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky800
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900

@Composable
fun VendorAccountsCard(
    accounts: List<AuthorizedUserDoc>,
    onAddAccount: () -> Unit,
    onEditAccount: (AuthorizedUserDoc) -> Unit,
    onToggleActive: (AuthorizedUserDoc, Boolean) -> Unit,
    onDeleteAccount: (AuthorizedUserDoc) -> Unit
) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SafetyOrange50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ManageAccounts,
                            contentDescription = null,
                            tint = SafetyOrange600,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Kelola Akun Vendor (RBAC)", style = MaterialTheme.typography.titleSmall, color = Slate900)
                        Text(
                            "Daftarkan email Google vendor & atur status aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }
                Button(
                    onClick = onAddAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_vendor_account_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Bootstrap admin info row
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Sky100,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        "Admin Utama (Permanen)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Sky800,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        BOOTSTRAP_ADMIN_EMAIL,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate900
                    )
                }
            }

            if (accounts.isEmpty()) {
                Text(
                    "Belum ada akun vendor terdaftar. Tekan \"+ Tambah\" untuk mendaftarkan email Google PIC subkon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                accounts.forEach { acc ->
                    val isBootstrap = acc.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vendor_account_row_${acc.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            acc.vendorName.ifBlank { "Administrator" },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Slate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (acc.role == CLOUD_ROLE_ADMIN) SafetyOrange100 else Emerald100
                                        ) {
                                            Text(
                                                if (acc.role == CLOUD_ROLE_ADMIN) "ADMIN" else "VENDOR",
                                                color = if (acc.role == CLOUD_ROLE_ADMIN) SafetyOrange700 else Emerald700,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        acc.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate600,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (acc.active) Emerald100 else Rose100
                                ) {
                                    Text(
                                        if (acc.active) "Aktif" else "Nonaktif",
                                        color = if (acc.active) Emerald700 else Rose700,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (!isBootstrap) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Switch(
                                            checked = acc.active,
                                            onCheckedChange = { onToggleActive(acc, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = Emerald600
                                            ),
                                            modifier = Modifier.testTag("toggle_vendor_active_${acc.id}")
                                        )
                                        Text(
                                            if (acc.active) "Akses Aktif" else "Akses Dinonaktifkan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Slate600
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { onEditAccount(acc) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Akun", tint = Slate600, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteAccount(acc) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus Akun", tint = Rose600, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VendorAccountEditorDialog(
    initial: AuthorizedUserDoc?,
    onDismiss: () -> Unit,
    onSave: (email: String, vendorName: String, role: String, active: Boolean, isExisting: Boolean) -> String?
) {
    val isExisting = initial != null
    var email by remember(initial) { mutableStateOf(initial?.email.orEmpty()) }
    var vendorName by remember(initial) { mutableStateOf(initial?.vendorName.orEmpty()) }
    var role by remember(initial) { mutableStateOf(initial?.role ?: CLOUD_ROLE_VENDOR) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth(0.94f)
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
                    Text(
                        if (isExisting) "Edit Akun Terotorisasi" else "Daftarkan Akun Vendor / Admin",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { if (!isExisting) email = it },
                        readOnly = isExisting,
                        label = { Text("Email Google *") },
                        placeholder = { Text("pic.vendor@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_account_email_input")
                    )

                    OutlinedTextField(
                        value = vendorName,
                        onValueChange = { vendorName = it },
                        label = { Text(if (role == CLOUD_ROLE_VENDOR) "Nama Perusahaan Vendor *" else "Nama Label (Opsional)") },
                        placeholder = { Text("cth: PT Karya Utama MEP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_account_company_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(CLOUD_ROLE_VENDOR to "Vendor (PIC)", CLOUD_ROLE_ADMIN to "Admin").forEach { (key, label) ->
                            val selected = role == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) SafetyOrange600 else Slate50,
                                border = BorderStroke(1.dp, if (selected) SafetyOrange600 else Slate200),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { role = key }
                                    .testTag("vendor_role_chip_$key")
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color.White else Slate700,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status Otorisasi Aktif", style = MaterialTheme.typography.labelLarge, color = Slate900)
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Emerald600
                            )
                        )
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
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal", color = Slate600) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            errorMsg = onSave(email, vendorName, role, active, isExisting)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SafetyOrange600),
                        modifier = Modifier.height(48.dp).testTag("save_vendor_account_button")
                    ) {
                        Text("Simpan Akun")
                    }
                }
            }
        }
    }
}
