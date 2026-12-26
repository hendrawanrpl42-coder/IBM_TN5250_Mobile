package com.example.ui.profiles

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionProfile
import java.util.UUID

@Composable
fun ProfileEditorDialog(
    existing: ConnectionProfile?,
    onDismiss: () -> Unit,
    onSave: (ConnectionProfile) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var host by remember { mutableStateOf(existing?.host.orEmpty()) }
    var portText by remember { mutableStateOf((existing?.port ?: 992).toString()) }
    var ssl by remember { mutableStateOf(existing?.ssl ?: true) }
    var trustAllCerts by remember { mutableStateOf(existing?.trustAllCerts ?: false) }
    var user by remember { mutableStateOf(existing?.user.orEmpty()) }
    var deviceName by remember { mutableStateOf(existing?.deviceName.orEmpty()) }
    var terminalType by remember { mutableStateOf(existing?.terminalType ?: "IBM-3179-2") }
    var codePage by remember { mutableStateOf(existing?.codePage ?: "CP037") }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existing == null) "Tambah Host IBM i" else "Edit Host IBM i")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nama Profil *") },
                    placeholder = { Text("Contoh: AS/400 Kantor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )

                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; errorMsg = null },
                    label = { Text("Host / IP Address *") },
                    placeholder = { Text("pub400.com atau 192.168.1.10") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("profile_host_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = {
                            if (it.all { ch -> ch.isDigit() }) portText = it
                            errorMsg = null
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("profile_port_input")
                    )
                    FilterChip(
                        selected = !ssl && portText == "23",
                        onClick = { ssl = false; portText = "23" },
                        label = { Text("23 Plain") }
                    )
                    FilterChip(
                        selected = ssl && portText == "992",
                        onClick = { ssl = true; portText = "992" },
                        label = { Text("992 TLS") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gunakan TLS / SSL", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Standar port 992 untuk koneksi terenkripsi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = ssl,
                        onCheckedChange = { checked ->
                            ssl = checked
                            if (checked && portText == "23") portText = "992"
                            if (!checked && portText == "992") portText = "23"
                        },
                        modifier = Modifier.testTag("profile_ssl_switch")
                    )
                }

                if (ssl) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Trust Self-Signed Cert", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Aktifkan untuk sertifikat internal kantor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = trustAllCerts,
                            onCheckedChange = { trustAllCerts = it },
                            modifier = Modifier.testTag("profile_trust_switch")
                        )
                    }
                }

                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it.uppercase().take(10) },
                    label = { Text("Device Name / DEVNAME (opsional)") },
                    placeholder = { Text("Kosong = otomatis server") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("profile_devname_input")
                )

                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it.uppercase().take(10) },
                    label = { Text("Default User ID (opsional)") },
                    placeholder = { Text("Kosong = isi saat Sign On") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("profile_user_input")
                )

                Text("Ukuran Layar (Terminal Type)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = terminalType == "IBM-3179-2",
                        onClick = { terminalType = "IBM-3179-2" },
                        label = { Text("24×80") }
                    )
                    FilterChip(
                        selected = terminalType == "IBM-3477-FC",
                        onClick = { terminalType = "IBM-3477-FC" },
                        label = { Text("27×132") }
                    )
                }

                Text("Code Page (EBCDIC)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = codePage == "CP037",
                        onClick = { codePage = "CP037" },
                        label = { Text("CP037 (US)") }
                    )
                    FilterChip(
                        selected = codePage == "CP500",
                        onClick = { codePage = "CP500" },
                        label = { Text("CP500 (Intl)") }
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanHost = host.trim()
                    val parsedPort = portText.toIntOrNull()
                    when {
                        cleanName.isEmpty() -> errorMsg = "Nama profil wajib diisi."
                        cleanHost.isEmpty() -> errorMsg = "Host atau IP wajib diisi."
                        parsedPort == null || parsedPort !in 1..65535 ->
                            errorMsg = "Port harus antara 1 sampai 65535."
                        else -> {
                            onSave(
                                ConnectionProfile(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    name = cleanName,
                                    host = cleanHost,
                                    port = parsedPort,
                                    user = user.trim().uppercase(),
                                    deviceName = deviceName.trim().uppercase(),
                                    ssl = ssl,
                                    trustAllCerts = if (ssl) trustAllCerts else false,
                                    terminalType = terminalType,
                                    codePage = codePage,
                                    description = description.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("profile_save_btn")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
