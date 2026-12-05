package com.alkaidlab.sunshine.ui.components

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.provider.Settings
import com.alkaidlab.sunshine.controller.*
import com.alkaidlab.sunshine.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun ControllerSettings(onTest: () -> Unit) {
    val context = LocalContext.current
    ControllerAdapter.initialize(context)
    val status by ControllerAdapter.status.collectAsState()
    val captured by ControllerAdapter.captured.collectAsState()
    val revision by ControllerAdapter.settingsRevision.collectAsState()
    val enabled = remember(revision) { ControllerAdapter.enabled() }
    val bindings = remember(revision) { ControllerAdapter.bindings() }
    var selected by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(15) }
    SectionCard("Controller and remote adapter", Icons.Default.SportsEsports) {
        SettingSwitch("Global adapter", "Starts with the Sunshine service and lets you control your phone even when not streaming", enabled, true, ControllerAdapter::setEnabled)
        Text(status.detail, color = TextSecondary)
        FilledTonalButton(onClick = onTest) { Text("Open controller test page") }
        Text(if (status.systemNavigation) "System UI hierarchy navigation connected" else "System UI hierarchy navigation disconnected", color = TextSecondary)
        if (!status.systemNavigation) TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text("Open accessibility settings") }
        Text("LB / RB immediately switch to the parent menu at the current position. Press LT to open the quick actions wheel and RT to open the frequently used apps wheel; hold to keep it open, select with either stick, and release the trigger to activate. Release while centered to cancel. Native game mode preserves the game's triggers.", color = TextSecondary)
        Text("Frequently used apps source: ${status.frequentAppsSource}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text("Available for both direct phone connections and Moonlight receivers. A: confirm, B: back, X: recent apps, Y: notification shade; D-pad / left stick: move focus, right stick: scroll. L3 toggles mouse mode; R3 toggles native game mode. Return to the home screen to restore system mappings. The current mode remains active when you open apps and games.",
            style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text("Mouse mode: Use the left stick to move the cursor; A is left-click and B is right-click. Press and hold, long-press, and drag are supported; X and Y continue to perform system actions. Native game mode still supports switching back with R3 and the Home button; additional shortcuts are Start＋B for Back, Start＋X for Recent apps, and Start＋Y for the notification shade. Long-press Start＋Select for about one second to restore navigation and return to the home screen. Back follows system rules; Home and Recent apps can exit apps that intercept Back.",
            style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        if (!status.running) Text("Takes effect after starting the Sunshine service from the home screen.", color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mode in ControllerMode.values()) OutlinedButton(onClick = { ControllerAdapter.mode(mode) }, enabled = status.ready) { Text(mode.title) }
        }
        status.devices.forEach { device ->
            SettingSwitch(device.name, "${if (device.kind == "gamepad") "Local gamepad" else "Local remote"} · ${status.modes[device.id]?.title ?: "Unassigned"}${if (device.grabbed) " · Captured" else ""}",
                device.enabled, status.ready) { ControllerAdapter.deviceEnabled(device, it) }
        }
        val remote = status.modes.filterKeys { it.startsWith("remote:") }
        remote.forEach { (id, mode) -> Text("Moonlight controller ${id.substringAfter(':').toIntOrNull()?.plus(1) ?: ""} · ${mode.title}") }
        if (status.devices.isEmpty() && remote.isEmpty()) Text("No controller or dedicated directional remote detected. It will take over automatically when connected.", color = TextSecondary)
        Text("Custom buttons", style = MaterialTheme.typography.titleMedium)
        val tokens = (ControllerButtons.tokens.values + listOf("POWER") + bindings.keys).distinct()
        tokens.forEach { token ->
            Row(Modifier.fillMaxWidth().clickable { selected = token }.padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(token); Text(ControllerButtons.action(token, bindings).title, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { seconds = 15; recording = true; ControllerAdapter.capture() }, enabled = status.ready) { Text("Record another button") }
            TextButton(onClick = ControllerAdapter::resetBindings) { Text("Restore default bindings") }
        }
        Text("System navigation shortcuts are fixed and always enabled to prevent losing the ability to go back after customization. The remote's power button opens the system power menu, where you can confirm shutdown.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
    if (recording) {
        LaunchedEffect(captured) {
            if (captured != null) {
                if (!captured!!.startsWith("SYS_") && captured != "ESCAPE") selected = captured
                recording = false
            }
        }
        LaunchedEffect(Unit) {
            while (seconds > 0) { delay(1000); seconds-- }
            recording = false; ControllerAdapter.stopCapture()
        }
        DisposableEffect(Unit) { onDispose { ControllerAdapter.stopCapture() } }
        AlertDialog(onDismissRequest = { recording = false }, title = { Text("Press the button to bind") },
            text = { Text("Supports local controllers, remotes, and Moonlight controllers. Waiting for $seconds seconds; the current button is only used for input.") },
            confirmButton = { TextButton(onClick = { recording = false }) { Text("Cancel") } })
    }
    selected?.let { token ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Bind $token") },
            text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                ControllerAction.values().forEach { action ->
                    Row(Modifier.fillMaxWidth().clickable { ControllerAdapter.bind(token, action); selected = null }.padding(vertical = 6.dp)) {
                        RadioButton(selected = ControllerButtons.action(token, bindings) == action, onClick = { ControllerAdapter.bind(token, action); selected = null })
                        Text(action.title, Modifier.padding(top = 12.dp))
                    }
                }
            } }, confirmButton = { TextButton(onClick = { selected = null }) { Text("Cancel") } })
    }
}
