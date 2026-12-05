package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.data.EncoderCapability
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.i18n.AppLanguage
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@Composable
fun SettingsScreen(viewModel: SunshineViewModel, onOpenLogs: () -> Unit = {}, onFollowSystemTheme: () -> Unit = {},
    onOpenFaq: () -> Unit = {}, onOpenExperimental: () -> Unit = {},
    onOpenControllerTest: () -> Unit = {}, onLanguageChanged: () -> Unit = {}) {
    val config by viewModel.config.collectAsState()
    val draft by viewModel.settingsDraft.collectAsState()
    val saving by viewModel.configSaving.collectAsState()
    val saveError by viewModel.settingsSaveError.collectAsState()
    val startup by viewModel.serviceStartup.collectAsState()
    val startupSaving by viewModel.instantConnectSaving.collectAsState()
    val startupError by viewModel.instantConnectError.collectAsState()
    val captureStatus by viewModel.captureStartupStatus.collectAsState()
    var advanced by rememberSaveable { mutableStateOf(false) }
    var restart by remember { mutableStateOf(false) }
    var languageExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val selectedLanguage = AppLanguage.selectedTag(context)
    val current = draft
    val errors = current?.errors().orEmpty()
    val focusManager = LocalFocusManager.current
    var focusedInputBounds by remember { mutableStateOf<Rect?>(null) }
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    fun edit(key: String, value: String) = viewModel.editSetting(key, value)
    @Composable fun number(label: String, hint: String, key: String) {
        NumberSetting(label, hint, current?.get(key).orEmpty(), errors[key], onChange = { edit(key, it) },
            onCommit = { viewModel.finishSettingEdit(key) }, onFocusBounds = { focusedInputBounds = it })
    }

    Column(Modifier.fillMaxSize().onGloballyPositioned { pageOrigin = it.boundsInRoot().topLeft }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                focusedInputBounds?.let { bounds ->
                    if (!bounds.contains(down.position + pageOrigin)) focusManager.clearFocus()
                }
            }
        }) {
        LazyColumn(Modifier.weight(1f), contentPadding = PagePadding,
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item { PageHeader("Settings", "Adjust display, encoder, and connection settings") }
            item { SectionCard("App language", Icons.Default.Language) {
                Text("Choose the language used for app labels, help, and status messages.", color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium)
                Box {
                    OutlinedButton(onClick = { languageExpanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(AppLanguage.options.firstOrNull { it.tag == selectedLanguage }?.label ?: "System default",
                            modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ExpandMore, null)
                    }
                    DropdownMenu(expanded = languageExpanded, onDismissRequest = { languageExpanded = false }) {
                        AppLanguage.options.forEach { option ->
                            DropdownMenuItem(
                                text = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    RadioButton(selected = selectedLanguage == option.tag, onClick = null)
                                    Spacer(Modifier.width(8.dp)); Text(option.label)
                                } },
                                onClick = {
                                    languageExpanded = false
                                    if (selectedLanguage != option.tag) {
                                        AppLanguage.set(context, option.tag)
                                        onLanguageChanged()
                                    }
                                })
                        }
                    }
                }
            } }
            item { SectionCard("Service & startup", Icons.Default.PowerSettingsNew) {
                SettingSwitch("Connect on boot", "Automatically run the service and prepare screen capture after the first unlock at boot, without opening the Sunshine home screen", startup.instantConnect, !startupSaving) {
                    viewModel.setInstantConnect(it)
                }
                if (startupSaving) Text("Saving and preparing background authorization…", color = TextSecondary)
                if (startupError != null) Text(startupError.orEmpty(), color = AccentRed)
                if (startup.instantConnect) {
                    Text(captureStatus, color = PrimaryCyan, style = MaterialTheme.typography.bodyMedium)
                    Text("Restore on streaming request if screen capture stops working; wait while other casting tools are in use, then prepare again when they’re done.", color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium)
                }
                SettingSwitch("Keep service running and recover from errors", "Keep the running notification; automatically restart the service if the system reclaims it. Don’t restart it automatically when stopped manually.",
                    startup.keepAlive, !startupSaving && !startup.instantConnect) { viewModel.setServiceStartup(keepAlive = it) }
                Text("Connect on boot includes keeping the service running. On Android 10–13, the first time you enable it, you must use Shizuku to authorize background screen capture once; boot-time screen capture won’t require opening the manager again. Remote control still requires the Shizuku service to be available.",
                    color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            } }
            if (saveError != null) item { SectionCard("Settings not saved", Icons.Default.ErrorOutline) {
                Text(saveError.orEmpty(), color = AccentRed, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { viewModel.retrySettingsSave() }, enabled = !saving) { Text("Retry") }
            } }
            if (current == null) item { SectionCard {
                Text("Reading device settings…", color = TextSecondary)
                TextButton(onClick = { viewModel.fetchAll() }) { Text("Reload") }
            } } else {
                item { SectionCard("Video encoding", Icons.Default.Memory) {
                    EncoderChoice("H.264 encoder", current["encoder_h264"], config?.encoderOptions.orEmpty().filter { it.mime == "video/avc" }, true) { edit("encoder_h264", it) }
                    EncoderChoice("H.265 / HEVC encoder", current["encoder_hevc"], config?.encoderOptions.orEmpty().filter { it.mime == "video/hevc" }, true) { edit("encoder_hevc", it) }
                    Text("Automatic: Prefer the system default encoder and try other encoders if startup fails. If a specified encoder fails, you’ll be prompted to switch.",
                        style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    SettingSwitch("Allow HEVC", "Client can request H.265 encoding", current["hevc_mode"] != "disabled") { edit("hevc_mode", if (it) "enabled" else "disabled") }
                } }
                item { SectionCard("Picture and performance", Icons.Default.SlowMotionVideo) {
                    number("Frame rate limit", "FPS · 15–240", "max_stream_fps")
                    Text("Choose the resolution and aspect ratio to the right of “Streaming Status” on the home screen: by default, it follows the host’s current size; full screen adjusts it as requested by Moonlight. Your selection is saved and can be changed during streaming.",
                        style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    SettingSwitch("Keep sending frames for static images", "Turn off to reduce frames sent when the image is static; turn on if you experience pauses", current.checked("repeat_frames"), true) { edit("repeat_frames", it.toString()) }
                } }
                item { SectionCard("Virtual display", Icons.Default.DesktopWindows) {
                    val mode = current["virtual_screen_mode"]
                    SettingSwitch("Second-screen desktop mode", "Off by default: enabling the virtual display turns off the phone’s display panel and continues showing the host’s content; enable this option to use a separate desktop", mode == "desktop", true) {
                        edit("virtual_screen_mode", if (it) "desktop" else "screen_off")
                    }
                    if (mode == "desktop") {
                        val systemDesktop = current["virtual_screen_desktop"] == "system"
                        Column(Modifier.fillMaxWidth().padding(start = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Desktop mode option", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                RadioButton(selected = !systemDesktop, onClick = { edit("virtual_screen_desktop", "sunshine") })
                                Text("Full-screen Sunshine desktop (default)")
                            }
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                RadioButton(selected = systemDesktop, onClick = { edit("virtual_screen_desktop", "system") })
                                Text("Built-in device desktop (DeX, etc.)")
                            }
                            Text(if (systemDesktop) "Use Samsung DeX or the system’s secondary desktop provided by this device, keeping the system home screen and taskbar. The device must support this feature."
                                else "Sunshine temporarily becomes the virtual display’s home screen; the Back and Home buttons won’t exit. “Exit desktop” returns to the phone’s home screen while keeping the virtual display and full-screen streaming with the screen off.",
                                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            number("Virtual display density", "DPI · 120–640", "virtual_screen_density")
                        }
                    } else Text("Stream with the main screen off: Moonlight displays the phone’s existing home screen and apps, turning off only the phone’s physical display panel.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Settings take effect the next time you tap “Enable virtual display” on the home screen. The second display is created at the resolution requested by Moonlight; the display is restored when the last connection ends.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                } }
                item { SectionCard("Bitrate and buffering", Icons.Default.Speed) {
                    number("Minimum bitrate", "Kbps · 1000–150000", "min_bitrate")
                    number("Maximum bitrate", "Kbps · 1000–150000", "max_bitrate")
                    number("Audio buffer", "ms · 20–100", "audio_buffer_ms")
                    SettingSwitch("Wi-Fi low-latency mode", "Request low-latency mode during the connection; this may increase power consumption", current.checked("wifi_low_latency"), true) { edit("wifi_low_latency", it.toString()) }
                } }
                item { SectionCard("Network and services", Icons.Default.SettingsEthernet) {
                    SettingSwitch("IPv4 + IPv6 dual stack", "Allow connections through reachable IPv6 addresses", current["address_family"] == "both", true) { edit("address_family", if (it) "both" else "ipv4") }
                    TextButton(onClick = { advanced = !advanced }, contentPadding = PaddingValues(0.dp)) {
                        Text(if (advanced) "Collapse advanced options" else "Advanced options")
                        Icon(if (advanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                    }
                    if (advanced) {
                        number("Streaming port", "Service restart required after changes", "port")
                        number("Management port", "Service restart required after changes", "web_port")
                        OutlinedButton(onClick = { restart = true }, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp)); Text("Restart service")
                        }
                    }
                } }
                item { SectionCard("Appearance", Icons.Default.Palette) {
                    TextButton(onClick = onFollowSystemTheme) { Text("Restore system appearance") }
                } }
                item { ControllerSettings(onTest = onOpenControllerTest) }
            }
                item { SectionCard("Maintenance", Icons.Default.Build) {
                    TextButton(onClick = onOpenFaq, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.HelpOutline, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp)); Text("Frequently asked questions", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ChevronRight, null)
                    }
                    TextButton(onClick = onOpenLogs, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Terminal, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp)); Text("Runtime log", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ChevronRight, null)
                    }
                } }
                item { AboutSection() }
                item { AppUpdateCard() }
                item { SectionCard("Experimental features", Icons.Default.Science) {
                    TextButton(onClick = onOpenExperimental, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Science, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp)); Text("Experimental features", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ChevronRight, null)
                    }
                } }
        }
    }
    if (restart) AlertDialog(onDismissRequest = { restart = false }, title = { Text("Restart Sunshine service?") },
        text = { Text("Connected clients will be disconnected. The current settings will be applied after restarting.") },
        confirmButton = { TextButton(onClick = { viewModel.restartServer(); restart = false }) { Text("Restart") } },
        dismissButton = { TextButton(onClick = { restart = false }) { Text("Cancel") } })
}

@Composable
private fun NumberSetting(label: String, hint: String, value: String, error: String?, onChange: (String) -> Unit,
    onCommit: () -> Unit, onFocusBounds: (Rect?) -> Unit) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    DisposableEffect(Unit) {
        onDispose { if (focused) { onFocusBounds(null); onCommit() } }
    }
    OutlinedTextField(value, onChange, modifier = Modifier.fillMaxWidth()
        .onGloballyPositioned { bounds = it.boundsInRoot(); if (focused) onFocusBounds(bounds) }
        .onFocusChanged { state ->
            if (state.isFocused) { focused = true; onFocusBounds(bounds) }
            else if (focused) { focused = false; onFocusBounds(null); onCommit() }
        }, label = { Text(label) },
        singleLine = true, isError = error != null,
        supportingText = { Text(error ?: hint) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        shape = MaterialTheme.shapes.small)
}

@Composable
private fun EncoderChoice(label: String, selected: String, options: List<EncoderCapability>, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.small) {
                Text(if (selected == "auto") "Automatic · Prefer system default" else selected, modifier = Modifier.weight(1f),
                    color = if (enabled) TextPrimary else TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Default.ExpandMore, null)
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.widthIn(max = 360.dp)) {
                DropdownMenuItem(text = { Text("Automatic · Prefer system default") }, onClick = { onSelect("auto"); expanded = false })
                options.distinctBy { it.name }.forEach { option ->
                    DropdownMenuItem(text = { Column { Text(option.name, style = MaterialTheme.typography.bodyMedium)
                        Text(if (option.hardware) "Hardware encoder" else "Software encoder", color = TextSecondary, style = MaterialTheme.typography.bodySmall) } },
                        onClick = { onSelect(option.name); expanded = false })
                }
            }
        }
        if (selected != "auto" && options.none { it.name == selected })
            Text("This encoder isn't listed for this device. Please switch options.", color = AccentOrange, style = MaterialTheme.typography.bodyMedium)
    }
}
