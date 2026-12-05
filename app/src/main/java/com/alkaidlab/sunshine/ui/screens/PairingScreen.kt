package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.data.ClientItem
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@Composable
fun PairingScreen(viewModel: SunshineViewModel) {
    val clients by viewModel.clients.collectAsState()
    var pin by rememberSaveable { mutableStateOf("") }
    var rename by remember { mutableStateOf<ClientItem?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var unpair by remember { mutableStateOf<ClientItem?>(null) }
    var unpairAll by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    fun submit() { if (pin.length == 4) { viewModel.submitPin(pin); pin = "" } }
    LaunchedEffect(Unit) { viewModel.fetchClients() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { PageHeader("Devices", "${clients.size} devices paired") {
            IconButton(onClick = { viewModel.fetchAll() }) { Icon(Icons.Default.Refresh, "Refresh devices") }
        } }
        item { SectionCard("Pair new device", Icons.Default.AddLink) {
            Text("Tap this device in Moonlight, then enter the 4-digit code shown on the client below.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            PinField(pin, { pin = it }, Modifier.fillMaxWidth(), ::submit)
            PrimaryButton(onClick = ::submit, enabled = pin.length == 4, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Confirm pairing")
            }
        } }
        item { Text("Paired devices", style = MaterialTheme.typography.titleMedium) }
        if (clients.isEmpty()) item { SectionCard {
            EmptyState(Icons.Default.Devices, "No paired devices yet", "Add the connection address from the home screen in Moonlight to start pairing.")
        } }
        items(clients, key = { it.uuid }) { client ->
            var details by rememberSaveable(client.uuid) { mutableStateOf(false) }
            SectionCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Devices, null, tint = PrimaryCyan, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(client.name, style = MaterialTheme.typography.titleMedium)
                        Text("Device ID · ${client.uuid.take(8)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (client.active) StatusTag("Streaming", AccentGreen)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { rename = client; name = client.name }) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Rename")
                    }
                    TextButton(onClick = { details = !details }) { Text(if (details) "Collapse" else "Details") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { unpair = client }) { Icon(Icons.Default.LinkOff, "Unpair ${client.name}", tint = AccentRed) }
                }
                if (details) {
                    Text(client.uuid, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    TextButton(onClick = { clipboard.setText(AnnotatedString(client.uuid)) }) { Text("Copy device ID") }
                }
            }
        }
        if (clients.isNotEmpty()) item {
            TextButton(onClick = { unpairAll = true }, colors = ButtonDefaults.textButtonColors(contentColor = AccentRed)) {
                Text("Unpair all devices")
            }
        }
    }
    rename?.let { target ->
        AlertDialog(onDismissRequest = { rename = null }, title = { Text("Device name") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { viewModel.renameClient(target.uuid, name.trim()); rename = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { rename = null }) { Text("Cancel") } })
    }
    if (unpair != null || unpairAll) AlertDialog(onDismissRequest = { unpair = null; unpairAll = false },
        title = { Text(if (unpairAll) "Unpair all devices?" else "Unpair ${unpair?.name}?") },
        text = { Text("You’ll need to enter the pairing code again to reconnect.") },
        confirmButton = { TextButton(onClick = {
            if (unpairAll) viewModel.unpairAll() else unpair?.let { viewModel.unpairClient(it.uuid) }
            unpair = null; unpairAll = false
        }) { Text("Unpair", color = AccentRed) } },
        dismissButton = { TextButton(onClick = { unpair = null; unpairAll = false }) { Text("Cancel") } })
}
