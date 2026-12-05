package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@Composable
fun ExperimentalScreen(viewModel: SunshineViewModel, onBack: () -> Unit = {}) {
    var testingController by remember { mutableStateOf(false) }
    if (testingController) { ControllerTestScreen { testingController = false }; return }
    val draft by viewModel.settingsDraft.collectAsState()
    val state by viewModel.virtualScreenState.collectAsState()
    val saveError by viewModel.settingsSaveError.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Default.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back to settings")
            }
            PageHeader("Experimental features", "Global gamepad / remote adapter and second screen")
        }
        if (saveError != null) item { SectionCard("Settings not saved", Icons.Default.ErrorOutline) {
            Text(saveError.orEmpty(), color = AccentRed)
            TextButton(onClick = viewModel::retrySettingsSave) { Text("Retry") }
        } }
        item { ControllerSettings { testingController = true } }
        item { SectionCard("Samsung DeX", Icons.Default.DesktopWindows) {
            Text("In Settings → Virtual Display, turn on “Second-screen desktop mode,” then select the device’s built-in desktop (DeX, etc.). By default, turning on the virtual display only streams with the main screen off.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Text("Phones that support DeX for PC use Sunshine Local DeX; make sure it’s connected. An independent DeX second screen runs at the resolution requested by Moonlight when it was created, retaining Samsung’s native home screen and taskbar. On tablets, you can open system DeX and stream the main screen directly without creating a second screen. Standard second screens use the Sunshine home screen.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        } }
        item { SectionCard("Second-screen refresh rate", Icons.Default.Speed) {
            SettingSwitch("Request a high refresh rate", "Configure the second screen to match Moonlight’s requested frame rate, without changing the receiver app", draft?.get("experimental_desktop_high_refresh") != "false", draft != null) {
                viewModel.editSetting("experimental_desktop_high_refresh", it.toString())
            }
            Text("For example, when the receiver requests 120 FPS, try creating a 120 Hz second screen. Display refresh rate and streaming frame rate are recorded separately so you can verify the actual results.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Text("Some older systems lock virtual displays to 60 Hz. This setting requests a refresh rate supported by the system; frame interpolation during streaming does not count as an increase in desktop refresh rate.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        } }
        item { SectionCard("Current second screen", Icons.Default.Info) {
            if (state.active && state.mode == "desktop") {
                Text(state.launcher, style = MaterialTheme.typography.titleMedium)
                Text("${state.width} × ${state.height} · ${state.actualRefreshRate} Hz", color = PrimaryCyan)
                Text("Requested refresh rate: ${state.requestedRefreshRate} Hz", color = TextSecondary)
                SettingSwitch("Turn off the main-screen panel", "Keep rendering on the second screen; restore the main screen when exiting the second screen", state.mainPanelOff, !state.busy) {
                    viewModel.setVirtualScreenPanelOff(it)
                }
                if (state.systemDexMirror && state.displayId == 0)
                    Text("You’re currently streaming the tablet’s main-screen DeX, not an independent second screen.", color = TextSecondary)
                if (state.detail.isNotBlank()) Text(state.detail, color = TextSecondary)
            } else Text("First, enable second-screen desktop mode in Settings and connect Moonlight, then tap “Enable virtual display” on the home screen. Changes take effect the next time you enable it.", color = TextSecondary)
        } }
    }
}
