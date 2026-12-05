package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alkaidlab.sunshine.service.SunshineLogManager
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@Composable
fun LogsScreen(viewModel: SunshineViewModel, onBack: () -> Unit = {}) {
    val logs by viewModel.logs.collectAsState()
    val list = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    var errorsOnly by rememberSaveable { mutableStateOf(false) }
    var follow by rememberSaveable { mutableStateOf(true) }
    var clear by remember { mutableStateOf(false) }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    val filtered = remember(logs, query, errorsOnly) {
        logs.filter { line -> (!errorsOnly || line.contains("ERR", true) || line.contains("FAIL", true)) && line.contains(query, true) }
    }
    LaunchedEffect(dragged) { if (dragged) follow = false }
    LaunchedEffect(filtered, follow) { if (follow && filtered.isNotEmpty()) list.scrollToItem(filtered.lastIndex) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Icon(Icons.Default.ArrowBack, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Back to settings")
        }
        PageHeader("Logs", "Live log · ${logs.size} entries") {
            IconButton(onClick = { clear = true }, enabled = logs.isNotEmpty()) { Icon(Icons.Default.DeleteOutline, "Clear logs") }
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Search logs") }, leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } },
            shape = MaterialTheme.shapes.small)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = errorsOnly, onClick = { errorsOnly = !errorsOnly }, label = { Text("Errors only") })
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { follow = !follow }) {
                Icon(if (follow) Icons.Default.Pause else Icons.Default.VerticalAlignBottom, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp)); Text(if (follow) "Pause following" else "Follow latest")
            }
        }
        Surface(Modifier.fillMaxWidth().weight(1f).padding(bottom = 20.dp),
            color = CardBg, shape = MaterialTheme.shapes.medium) {
            if (filtered.isEmpty()) Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Default.Terminal, if (logs.isEmpty()) "No logs yet" else "No matching logs", "Try changing your search terms or turning off the error filter.")
            } else LazyColumn(state = list, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(filtered) { _, line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 19.sp,
                        color = if (line.contains("ERR", true) || line.contains("FAIL", true)) AccentRed else TextPrimary)
                }
            }
        }
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("Clear current logs?") },
        text = { Text("Cleared logs can’t be restored. New runtime logs will continue to be recorded.") },
        confirmButton = { TextButton(onClick = { SunshineLogManager.clear(); clear = false }) { Text("Clear", color = AccentRed) } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Cancel") } })
}
