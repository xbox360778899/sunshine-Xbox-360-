package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.BuildConfig
import com.alkaidlab.sunshine.service.StreamDisplayMode
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.i18n.AppLocalizer
import com.alkaidlab.sunshine.ui.theme.*
import com.alkaidlab.sunshine.ui.viewmodel.SunshineViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(viewModel: SunshineViewModel, onRequestMediaProjection: () -> Unit,
    onRequestShizuku: () -> Unit, onRequestBatteryOptimization: () -> Unit,
    onOpenPairing: () -> Unit = {}, onToggleTheme: () -> Unit = {}, darkTheme: Boolean = false) {
    val running by viewModel.isServiceRunning.collectAsState()
    val ip by viewModel.serviceIp.collectAsState()
    val vpn by viewModel.serviceVpnIp.collectAsState()
    val ipv6 by viewModel.serviceIpv6.collectAsState()
    val config by viewModel.config.collectAsState()
    val sessions by viewModel.runtimeSessions.collectAsState()
    val fullscreenBusy by viewModel.fullscreenBusy.collectAsState()
    val streamDisplayMode by viewModel.streamDisplayMode.collectAsState()
    val virtualScreen by viewModel.virtualScreenState.collectAsState()
    val perf by viewModel.perf.collectAsState()
    val diagnostics by viewModel.diagnostics.collectAsState()
    val capture by viewModel.isMediaProjectionGranted.collectAsState()
    val shizuku by viewModel.isShizukuGranted.collectAsState()
    val audio by viewModel.isAudioRecordGranted.collectAsState()
    val battery by viewModel.isBatteryOptimizedIgnored.collectAsState()
    var moreNetwork by rememberSaveable { mutableStateOf(false) }
    var moreMetrics by rememberSaveable { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { PageHeader("Xbox Stream", "Connect this Android device to Moonlight") {
            FilledTonalIconButton(onClick = onToggleTheme, modifier = Modifier.size(48.dp)) {
                Icon(if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    if (darkTheme) "Switch to Light Mode" else "Switch to Dark Mode", tint = PrimaryCyan)
            }
        } }
        item { SectionCard("Connect to a TV", Icons.Default.Cast) {
            Text("For low-latency streaming, install Moonlight on your Android TV or other TV-connected device, then pair it with Xbox Stream.",
                color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onOpenPairing, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.AddLink, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp)); Text("Pair a Moonlight TV or client")
            }
            OutlinedButton(onClick = {
                try {
                    context.startActivity(android.content.Intent(android.provider.Settings.ACTION_CAST_SETTINGS))
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, AppLocalizer.translate(context,
                        "Cast settings aren't available on this device. Try Quick Settings or your device's display settings."), android.widget.Toast.LENGTH_LONG).show()
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.Cast, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp)); Text("Open Android cast settings")
            }
            Text("The cast-settings shortcut only opens Android's cast-endpoint settings. It does not turn Xbox Stream into a Google Cast screen-mirroring sender.",
                color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        } }
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (sessions.isNotEmpty()) "Streaming" else if (running && capture) "Ready to connect" else "Ready to stream",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        StatusTag(if (running) "Service running" else "Service not running",
                            if (running) AccentGreen else AccentOrange)
                    }
                    Text(if (sessions.isNotEmpty()) "${sessions.size} clients connected"
                        else if (capture) "Add the address below in Moonlight, then enter the pairing code."
                        else "Allow screen recording before connecting with Moonlight.",
                        color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
                    if (!capture) PrimaryButton(onClick = onRequestMediaProjection, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ScreenShare, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp)); Text("Allow screen recording")
                    } else if (sessions.isNotEmpty()) {
                        PrimaryButton(onClick = viewModel::toggleVirtualScreen,
                            enabled = !virtualScreen.busy && !fullscreenBusy && (virtualScreen.active || shizuku),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(if (virtualScreen.active) Icons.Default.Close else Icons.Default.DesktopWindows, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp)); Text(if (virtualScreen.busy) "Switching display…" else if (virtualScreen.active) {
                                if (virtualScreen.mode == "screen_off") "Restore main screen" else "Exit virtual display"
                            } else "Enable virtual display")
                        }
                        if (virtualScreen.active) Text(if (virtualScreen.mode == "screen_off") "Main-screen streaming with screen off · Original main-screen display and controls"
                            else "Virtual display ${virtualScreen.width} × ${virtualScreen.height} · ${virtualScreen.launcher}",
                            color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium)
                        else Text(if (config?.virtualScreenMode == "desktop") "Second-screen desktop mode enabled · ${if (config?.virtualScreenDesktop == "system") "Built-in device desktop" else "Sunshine desktop"}"
                            else "Default screen-off streaming · Continue displaying the phone's original content", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium)
                        if (virtualScreen.busy && virtualScreen.detail.isNotBlank())
                            Text(virtualScreen.detail, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium)
                        if (virtualScreen.error != null)
                            Text(virtualScreen.error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        if (virtualScreen.error?.contains("Failed to start Shizuku display service") == true)
                            TextButton(onClick = {
                                val manager = com.alkaidlab.sunshine.service.ShizukuServiceBootstrap.managerPackage
                                    ?: "moe.shizuku.privileged.api"
                                val launch = context.packageManager.getLaunchIntentForPackage(manager)
                                try { checkNotNull(launch); context.startActivity(launch) } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, "Open the Shizuku／Stellar manager currently providing authorization", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }) { Text("Open the authorization manager and try again") }
                    } else PrimaryButton(onClick = onOpenPairing, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Default.AddLink, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp)); Text("Pair new device")
                    }
                }
            }
        }
        item { SectionCard("Connection address", Icons.Default.Wifi) {
            AddressRow("Local network", ip.takeUnless { it == "127.0.0.1" }, "Connect to Wi-Fi or Ethernet")
            TextButton(onClick = { moreNetwork = !moreNetwork }, contentPadding = PaddingValues(0.dp)) {
                Text(if (moreNetwork) "Collapse other connection methods" else "Other connection methods")
                Icon(if (moreNetwork) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (moreNetwork) {
                AddressRow("VPN / Tailscale", vpn, "No virtual network adapter detected")
                AddressRow("IPv6", ipv6 ?: config?.ipv6Address, "No public IPv6 address assigned")
                Text("Cross-network connections require both networks to be reachable and the relevant ports to be allowed through the firewall. You can also connect using a Tailscale address.",
                    color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text("Streaming port ${config?.port ?: "47989"} · Management port ${config?.webPort ?: "47990"}",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } }
        item { SectionCard("Streaming status", Icons.Default.ShowChart, action = {
            StreamDisplayModeToggle(streamDisplayMode, !fullscreenBusy && !virtualScreen.busy, viewModel::setStreamDisplayMode)
        }) {
            Text(if (streamDisplayMode == StreamDisplayMode.DEFAULT) "Default · Use the host's current resolution"
                else "Full screen · Follow the size and aspect ratio requested by Moonlight",
                color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            if (sessions.isEmpty()) {
                Text("Waiting for client connection", style = MaterialTheme.typography.titleMedium)
                Text("Display resolution, frame rate, and latency data will appear after connecting.", color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium)
            } else {
                sessions.forEach { session ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(session.clientName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusTag(session.codec)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("${session.width} × ${session.height} · ${session.fps} FPS",
                                color = TextSecondary, modifier = Modifier.weight(1f))
                        }
                        val target = diagnostics?.frames?.targets?.firstOrNull { it.threadId == session.videoThreadId }
                        val native = diagnostics?.video?.firstOrNull { it.threadId == session.videoThreadId }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Frame delivery ${target?.let { "%.1f".format(it.measuredFps) } ?: "—"} FPS", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text("GPU frame delivery ${target?.gpuHandoffMs?.let { "%.2f".format(it) } ?: "—"} ms", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text("RTT ${native?.controlRttMs?.toString() ?: "—"} ms", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text("Requested ${native?.requestedBitrateKbps?.takeIf { it > 0 }?.let { "%.1f".format(it / 1000.0) } ?: "—"} Mbps", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        session.appName?.let { Text(it, color = TextSecondary, style = MaterialTheme.typography.bodySmall) }

                    }
                }
                TextButton(onClick = { moreMetrics = !moreMetrics }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (moreMetrics) "Hide diagnostics" else "View diagnostics")
                    Icon(if (moreMetrics) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
                if (moreMetrics) diagnostics?.let { d ->
                    Text("Each stream’s RTT comes from its own streaming control channel and excludes screen capture, encoding, and display time.",
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("ICMP probe RTT: " + (perf.networkLatencyMs?.let { "%.1f ms".format(it) }
                        ?: if (perf.networkProbeIp == null) "No usable client address or response received" else "No new response received; sample has expired"),
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    d.frames.targets.forEachIndexed { index, target ->
                        Text("Stream ${index + 1} · ${target.width} × ${target.height} · Actual frame delivery ${ "%.1f".format(target.measuredFps)} FPS · Limit ${target.effectiveFps} FPS",
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Total frame delivery across streams ${ "%.1f".format(d.frames.targets.sumOf { it.measuredFps })} frames/s",
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("GPU P95 ${"%.2f".format(d.frames.handoffP95Ms)} ms · Coalesced frames ${d.frames.coalescedFrames}",
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Audio queued ${ "%.1f".format(d.audio.queuedMs)} ms · Total sent ${ "%.1f".format(d.perf.bitrateKbps / 1000.0)} Mbps",
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    d.video.forEach { v ->
                        Text(v.encoder, style = MaterialTheme.typography.bodyMedium)
                        Text("Send queue ${v.queueFrames} frames · Dropped ${v.queueDroppedFrames} frames · FEC ${v.fecPercentage}%",
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Text("Encode→output P95 ${v.submitToOutputP95Ms?.let { "%.1f".format(it) } ?: "—"} ms · Send P95 ${v.frameSendP95Ms?.let { "%.1f".format(it) } ?: "—"} ms",
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } }
        item { SectionCard("Device setup", Icons.Default.VerifiedUser) {
            PermissionRow("Screen capture", "Capture and stream the device screen", capture, onRequestMediaProjection)
            Divider(color = CardBorder)
            PermissionRow("Remote control", "Automatically prepare background input and virtual display services after Shizuku authorization", shizuku, onRequestShizuku)
            Divider(color = CardBorder)
            PermissionRow("Run in background", "Allow Sunshine to ignore battery optimizations", battery, onRequestBatteryOptimization)
            Divider(color = CardBorder)
            PermissionRow("Audio recording", "Used to stream app media audio", audio, null)
        } }
        item { Text(BuildConfig.VERSION_NAME, color = TextSecondary, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun AddressRow(title: String, value: String?, unavailable: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(value) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(1800); copied = false } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Text(value ?: unavailable, style = MaterialTheme.typography.titleMedium,
                fontFamily = if (value != null) FontFamily.Monospace else FontFamily.Default)
        }
        if (value != null) IconButton(onClick = { clipboard.setText(AnnotatedString(value)); copied = true }) {
            Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                if (copied) "Copied $title address" else "Copy $title address", tint = PrimaryCyan)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace)
        Text(unit, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PermissionRow(title: String, description: String, granted: Boolean, onAction: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (granted) Icons.Default.CheckCircleOutline else Icons.Default.RadioButtonUnchecked,
            null, tint = if (granted) AccentGreen else AccentOrange, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) Text("Ready", color = AccentGreen, style = MaterialTheme.typography.labelMedium)
        else if (onAction != null) TextButton(onClick = onAction) { Text("Settings") }
        else Text("Not authorized", color = AccentOrange, style = MaterialTheme.typography.labelMedium)
    }
}
