package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.data.AppItem
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(viewModel: SunshineViewModel) {
    val apps by viewModel.apps.collectAsState()
    val installed by viewModel.installedApps.collectAsState()
    val loading by viewModel.appsLoading.collectAsState()
    val loadError by viewModel.installedAppsError.collectAsState()
    val saving by viewModel.appSaving.collectAsState()
    var picker by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var delete by remember { mutableStateOf<AppItem?>(null) }
    var modeTarget by remember { mutableStateOf<AppItem?>(null) }
    var singleApp by remember { mutableStateOf(false) }
    val choices = remember(installed, search) { installed.filter { it.label.contains(search, true) || it.packageName.contains(search, true) } }
    LaunchedEffect(Unit) { viewModel.fetchApps() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { PageHeader("Apps", "Choose an entry to open directly in Moonlight") }
        item { PrimaryButton(onClick = { search = ""; picker = true; viewModel.loadInstalledApps() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Add app")
        } }
        if (apps.isEmpty()) item { SectionCard { EmptyState(Icons.Default.Apps, "No app entries yet", "Tap Add app to choose from apps that can be launched on this device.") } }
        items(apps, key = { it.id ?: it.name }) { app ->
            val desktop = app.cmd.isNullOrBlank()
            SectionCard(modifier = if (desktop) Modifier else Modifier.combinedClickable(
                onClick = { viewModel.launchApp(app) }, onLongClick = { modeTarget = app; singleApp = app.singleApp },
                onLongClickLabel = "Set streaming mode")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                        Icon(if (desktop) Icons.Default.DesktopWindows else Icons.Default.Apps, null,
                            tint = PrimaryCyan, modifier = Modifier.padding(12.dp).size(24.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(app.name, style = MaterialTheme.typography.titleMedium)
                        Text(if (desktop) "Mirror the entire device screen" else app.cmd.orEmpty(), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!desktop) IconButton(onClick = { modeTarget = app; singleApp = app.singleApp }) { Icon(Icons.Default.MoreVert, "Streaming options for ${app.name}") }
                }
                if (desktop) Text("Default desktop entry", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                else {
                    StatusTag(if (app.singleApp) "This app only · End this connection when you leave" else "Default · Switch freely between apps")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { viewModel.launchApp(app) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("Open on device")
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { delete = app }) { Icon(Icons.Default.DeleteOutline, "Delete ${app.name} entry", tint = AccentRed) }
                    }
                }
            }
        }
    }
    if (picker) Dialog(onDismissRequest = { if (!saving) picker = false }) {
        Surface(shape = MaterialTheme.shapes.large, color = CardBg) {
            Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Choose local app", style = MaterialTheme.typography.titleLarge)
                Text("Only the names and package names of launchable apps are read. The selected app will appear in Moonlight.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(search, { search = it }, label = { Text("Search by name or package name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), leadingIcon = { Icon(Icons.Default.Search, null) })
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (loadError != null) {
                    Text(loadError.orEmpty(), color = AccentRed)
                    TextButton(onClick = { viewModel.loadInstalledApps() }) { Text("Reload") }
                }
                LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!loading && choices.isEmpty()) item { Text("No matching apps found", color = TextSecondary, modifier = Modifier.padding(vertical = 20.dp)) }
                    items(choices, key = { it.packageName }) { candidate ->
                        val already = apps.any { it.cmd == candidate.packageName }
                        TextButton(onClick = {
                            var label = candidate.label
                            if (apps.any { it.name == label }) label += " (${candidate.packageName})"
                            viewModel.addApp(AppItem(name = label, cmd = candidate.packageName)) { if (it) picker = false }
                        }, enabled = !already && !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), contentPadding = PaddingValues(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(candidate.label, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.fillMaxWidth())
                                Text(candidate.packageName, color = TextSecondary, style = MaterialTheme.typography.bodySmall,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.fillMaxWidth())
                            }
                            if (already) Text("Added", style = MaterialTheme.typography.labelMedium)
                            else Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (saving) Text("Saving entry…", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { picker = false }, enabled = !saving, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
            }
        }
    }
    modeTarget?.let { app ->
        AlertDialog(onDismissRequest = { if (!saving) modeTarget = null }, title = { Text("Streaming mode for ${app.name}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeChoice("Default", "After opening the app, you can return to the desktop or switch to another app.", !singleApp, !saving) { singleApp = false }
                ModeChoice("Allow this app only", "Leaving only ends connections started from this entry. Notifications and floating windows won't trigger exit.", singleApp, !saving) { singleApp = true }
                Text("Takes effect the next time you open this entry from Moonlight. Restricted mode requires Shizuku to be connected and authorized.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } }, confirmButton = { TextButton(enabled = !saving, onClick = { viewModel.addApp(app.copy(singleApp = singleApp)) { if (it) modeTarget = null } }) { Text(if (saving) "Saving…" else "Save") } },
            dismissButton = { TextButton(onClick = { modeTarget = null }, enabled = !saving) { Text("Cancel") } })
    }
    delete?.let { app -> AlertDialog(onDismissRequest = { delete = null }, title = { Text("Delete ${app.name} entry?") },
        text = { Text("Only the entry in Moonlight will be deleted; the app will remain on your device.") },
        confirmButton = { TextButton(onClick = { viewModel.deleteApp(app.name); delete = null }) { Text("Delete", color = AccentRed) } },
        dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } }) }
}

@Composable
private fun ModeChoice(title: String, description: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
