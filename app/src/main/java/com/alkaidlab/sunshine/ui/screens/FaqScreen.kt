package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.BuildConfig
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*

private const val WEBSITE = "https://nanaoni.tech"
private const val REPOSITORY = "https://github.com/nanaoniiiii/sunshine"
private const val SHIZUKU_RELEASES = "https://github.com/RikkaApps/Shizuku/releases"
private const val SHIZUKU_GUIDE = "https://shizuku.rikka.app/zh-hans/guide/setup/"
private const val SHIZUKU_PLAY = "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"

@Composable
fun AboutSection() {
    SectionCard("About", Icons.Default.Info) {
        Text("Sunshine for Android", style = MaterialTheme.typography.titleLarge)
        Text(BuildConfig.VERSION_NAME, color = PrimaryCyan, style = MaterialTheme.typography.bodyMedium)
        Text("Use an Android phone or tablet as a streaming host to receive video and audio on another screen, with remote input via Shizuku. Supports H.264 / HEVC hardware encoding, streaming with the main screen off, independent second-screen desktops, device pairing, app management, and connection diagnostics. Use Moonlight or develop a custom receiver compatible with the streaming protocol.",
            color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Text("Author: Qigui · nanaoniiiii", style = MaterialTheme.typography.bodyLarge)
        HelpLink("Project website · nanaoni.tech", WEBSITE)
        HelpLink("GitHub · nanaoniiiii/sunshine", REPOSITORY)
        HelpLink("Author’s GitHub", "https://github.com/nanaoniiiii")
    }
}

@Composable
fun FaqScreen(onBack: () -> Unit = {}) {
    var expanded by rememberSaveable { mutableStateOf<String?>("fullscreen") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.Default.ArrowBack, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp)); Text("Back to settings")
            }
            PageHeader("Frequently asked questions", "Fullscreen, landscape, pairing, and Shizuku authorization")
        }
        item { FaqTopic("Streaming with the main screen off and second-screen desktops", expanded == "virtual", { expanded = if (expanded == "virtual") null else "virtual" }) {
            HelpText("Connect Moonlight first, then tap “Enable virtual display” on the home screen. By default, only the phone’s physical display is turned off; the receiver continues to show the phone’s existing content. To use an independent desktop, go to Settings → Virtual Display and turn on “Second-screen desktop mode”; two desktop options will then appear below. Tap Restore main screen to turn the display back on.")
            HelpText("Second-screen desktop mode offers two options: the default full-screen Sunshine desktop, which temporarily serves as the virtual display’s home screen and cannot be exited with the Back or Home button; or the device’s system desktop, which uses Samsung DeX or the device’s secondary home screen and retains the system desktop. The resolution is set according to Moonlight’s request when the screen is created. On tablets, you can enable DeX yourself and stream the main screen directly.")
            HelpText("“Exit desktop” on the Sunshine desktop returns to the phone’s main home screen, keeps it fullscreen at the current size, retains the virtual display, and turns off the phone’s display while streaming continues. To turn off the entire virtual display and restore the display, use the host’s Home button, the notification, or Ctrl+Alt+Esc. When the last receiver disconnects, the app exits automatically and restores the display settings.")
            HelpText("On the S20+ with its current Android 13 firmware, native DeX in portrait orientation hides some taskbar buttons. This issue has not been fixed; the native Samsung taskbar is retained.")
        } }
        item { FaqTopic("Moonlight image isn’t fullscreen or portrait video appears in a small area", expanded == "fullscreen", { expanded = if (expanded == "fullscreen") null else "fullscreen" }) {
            HelpText("1. First, check the requested resolution for this connection on the Sunshine home screen. Portrait content should request portrait dimensions (for example, 1440×3168), and landscape content should request landscape dimensions; rotating the client screen alone does not renegotiate the video size. After changing the resolution in Moonlight, exit and reconnect.")
            HelpText("2. Check the client’s custom resolution, swap width and height / automatically reverse resolution, screen orientation / follow device rotation, fill notch area, and video scaling mode. The names and locations may vary between Moonlight versions.")
            HelpText("3. To switch between fullscreen portrait and landscape on a phone: enable Sunshine’s “Fixed canvas rotation compatibility,” set Moonlight to a portrait resolution matching the host (for example, 1440×3168), turn off free rotation / free switching between portrait and landscape, and enable fill notch area. Lock the receiver to portrait. The Assisi build can enable “Portrait display mode,” or you can tap “Rotate screen” in the streaming menu to switch to portrait. Once the host video switches to landscape, rotate the receiving phone along with the video; touch input will be mapped accordingly.")
            HelpText("4. Sunshine captures at the host display size by default. The “Fullscreen” button next to the connection on the home screen adjusts the host canvas to the size requested by that connection; it cannot change the client’s display options. A single host canvas can match only one aspect ratio, so connections with other aspect ratios may have borders.")
            HelpText("“Fill” may crop the edges, while “Stretch to fullscreen” may distort the image; choose to preserve the full image if you’re okay with black bars. Increasing the bitrate won’t fix an aspect ratio mismatch.")
        } }
        item { FaqTopic("Landscape issues, orientation lock, or restoring orientation on exit", expanded == "rotation", { expanded = if (expanded == "rotation") null else "rotation" }) {
            HelpText("On the phone receiver, first follow the steps above to enable fixed-canvas rotation compatibility. On the computer receiver, you can disable this mode and enable auto-rotate so the video canvas directly swaps its width and height.")
            HelpText("First, try changing “Auto-rotate” in Sunshine under “Settings → Display & Smoothness”; the setting is saved automatically. Then check auto-rotate / orientation lock in your phone’s system settings. Some systems also have an “Allow system rotation” or similar switch you can try toggling. Available options depend on the system version.")
            HelpText("If you can’t find the relevant system setting, or the orientation is wrong after going full screen, first disconnect all Moonlight streaming sessions. This lets Sunshine restore the display size and rotation settings saved before full screen. Then reconnect. If you disconnect only one session, other connections are still using the host canvas, so the settings usually won’t be restored.")
            HelpText("Some desktops or apps only support portrait orientation (for example, some OPPO desktops). Forcing landscape may still leave empty space in the center or misalign icons. You can switch back to portrait or open an app that supports landscape. The full-screen button can’t provide a landscape layout for these apps.")
        } }
        item { FaqTopic("Download and start Shizuku, then authorize Sunshine", expanded == "shizuku", { expanded = if (expanded == "shizuku") null else "shizuku" }) {
            HelpLink("Shizuku GitHub downloads and previous versions", SHIZUKU_RELEASES)
            HelpLink("Shizuku Google Play", SHIZUKU_PLAY)
            HelpLink("Official Shizuku startup guide", SHIZUKU_GUIDE)
            HelpText("Android 11 and above: Connect your phone to Wi-Fi, then enable Developer options, USB debugging, and Wireless debugging. In Shizuku, tap Pair, then go to “Wireless debugging → Pair device with pairing code” in system settings. Keep the pairing screen open, enter the code from the Shizuku notification, then return to Shizuku and tap Start.")
            HelpText("Android 10 and below usually require starting Shizuku from a computer over USB: Enable USB debugging, connect the computer, and allow debugging authorization, then follow the startup command shown by your current version of Shizuku. This project requires Android 10 or above.")
            HelpText("After confirming that Shizuku shows the service as running, return to the Sunshine home screen and request Shizuku permission. Allow it in the authorization dialog. You can also check whether Sunshine is allowed in Shizuku’s authorized apps management. Shizuku running does not mean Sunshine has been authorized.")
            HelpText("After authorization, before starting the input / display service, Sunshine automatically prepares the current Shizuku / Stellar manager and itself for background operation: it identifies the manager currently providing the service, removes its Android background restrictions, and adds a battery optimization exemption. You don’t need to connect to Moonlight first. If multiple managers are installed, only the current one is handled; unknown managers keep their existing settings. The first time you use native DeX, you still need to accept Samsung’s system confirmation.")
            HelpText("In non-Root mode, you need to restart Shizuku after rebooting your phone; you usually don’t need to pair again. You may need to pair again if you delete the pairing record, revoke debugging authorization, or reset settings.")
        } }
        item { FaqTopic("Developer options: General settings", expanded == "general", { expanded = if (expanded == "general") null else "general" }) {
            HelpEntry("Developer options", "Turn on the main switch. This is commonly accessed by tapping the build number repeatedly under About phone; the exact steps vary by device.")
            HelpEntry("USB debugging", "Enable it and allow debugging authorization for your own computer.")
            HelpEntry("Wireless debugging", "Enable this when starting on the phone itself on Android 11 and above; connect to Wi-Fi when pairing.")
            HelpEntry("Disable / turn off ADB authorization timeout", "If available, enable this to reduce authorization expirations.")
            HelpEntry("Default USB configuration", "If the service stops when you unplug and reconnect the cable, try “No data transfer / Charge only”.")
            HelpEntry("Run in background", "Allow Shizuku and Sunshine to run in the background. Enable auto-start and remove battery restrictions as needed, and prevent cleanup tools from turning off Developer options or stopping the service.")
        } }
        item { FaqTopic("Additional settings to check on different phone systems", expanded == "brands", { expanded = if (expanded == "brands") null else "brands" }) {
            HelpText("Names, locations, and available switches may differ between versions of the same brand. Start with the general settings, then check the following items based on the issue you’re experiencing.")
            HelpEntry("Xiaomi / Redmi / POCO · MIUI / HyperOS", "On MIUI, check “USB debugging (Security settings)”; this is a separate switch from regular USB debugging. If this option is still available on HyperOS, check it first as well. Be sure to check this if the service has started but an operation reports insufficient permissions. If pairing notifications behave unexpectedly on older MIUI versions, try changing the notification style to “Android / Native style”.")
            HelpEntry("OPPO / OnePlus · ColorOS", "If ADB permissions are restricted, check for and turn off “Permission monitoring” in Developer options, if available. If you can’t find it in the Chinese interface, on some versions you can try opening language settings through system settings or the voice assistant, temporarily changing the device language to English, then searching for “Permission monitoring.” Restore your original language afterward. This is a troubleshooting method for some versions and doesn’t guarantee the option will appear. If you still can’t find it, consult the instructions for your current system and Shizuku versions.")
            HelpEntry("Meizu · Flyme", "If permissions are restricted, check for and turn off “Flyme Payment Protection,” if available; it may block some ADB operations.")
            HelpEntry("Huawei · EMUI", "Check “Allow ADB debugging in charge-only mode” to prevent the service from stopping when you unplug the data cable or switch to charge-only mode.")
            HelpEntry("Samsung · One UI", "If USB debugging is grayed out or cannot be enabled, check “Settings → Security and privacy → Auto Blocker” and turn off the relevant blocking option if needed. It may disable USB debugging or prevent downloaded APKs from being installed.")
            HelpEntry("vivo / iQOO · OriginOS / Funtouch OS", "Start with the general setup; there is no single additional toggle that applies to all versions. If you can’t find the pairing service after switching to system settings, check Shizuku’s background and network restrictions. Don’t blindly follow ColorOS tutorials that say to “turn off permission monitoring.”")
            HelpEntry("Pixel / stock Android, etc.", "Start with the general setup, then focus on wireless debugging discovery, pairing, authorization, and background operation.")
        } }
        item { FaqTopic("Authorization lost immediately, service stops, or pairing can’t be found", expanded == "permission", { expanded = if (expanded == "permission") null else "permission" }) {
            HelpText("First determine whether the Shizuku service has stopped, Sunshine hasn’t been authorized, or the service is running but the system is blocking an operation. Check Shizuku status, the list of authorized apps, and the relevant manufacturer settings. Screen recording, audio recording, and notification permissions must also be granted separately when prompted by Sunshine.")
            HelpText("If it keeps searching during pairing: allow Shizuku to run in the background and access the local network, keep Wi-Fi and wireless debugging on, and keep the system pairing-code window visible. Use split screen if needed. The pairing port differs from the wireless debugging connection port. If the pairing code expires, generate a new one.")
            HelpText("If authorization stops working immediately: check background restrictions, whether a cleanup tool has turned off developer options, ADB authorization timeout, and additional manufacturer settings. Restart Shizuku, then check Sunshine’s authorization again. If it still fails, update Shizuku from the official GitHub or Google Play. If the latest version is incompatible with your system, you can try another official version as described in the release notes, then restart and authorize it again.")
            HelpText("Changing versions is not guaranteed to resolve all manufacturer restrictions. Record your phone model, Android/system version, Shizuku version, and Sunshine runtime logs to help pinpoint the issue.")
        } }
        item { FaqTopic("How to pair Sunshine with Moonlight", expanded == "pairing", { expanded = if (expanded == "pairing") null else "pairing" }) {
            HelpText("1. Connect the host and client to the same local network where they can communicate, then start Sunshine and confirm on its home page that the service is running. Note the host IP. Guest Wi-Fi/AP isolation may prevent the devices from communicating.")
            HelpText("2. Add that IP in Moonlight and tap the host. When Moonlight displays a 4-digit PIN, enter it in Sunshine’s pairing dialog or on the “Pairing” page, then confirm the pairing and select a desktop or app to start streaming.")
            HelpText("3. Don’t enter the system wireless debugging pairing code in Sunshine. Wireless debugging pairing is used to start Shizuku; Moonlight’s 4-digit PIN is used to connect to Sunshine. These are separate processes.")
            HelpText("If pairing fails, first check the IP, both network connections, the host service, and any pending pairing requests. If needed, delete the old host entry on the client and pair again. After a non-Root restart, start Shizuku first; you usually don’t need to pair Moonlight again.")
        } }
        item { SectionCard("References & feedback", Icons.Default.Link) {
            HelpLink("Official Shizuku guide", SHIZUKU_GUIDE)
            HelpLink("Report an issue · GitHub Issues", "$REPOSITORY/issues")
            Text("Manufacturer settings may vary by device version. Documentation updated: 2026-10-14.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        } }
    }
}

@Composable
private fun FaqTopic(title: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    SectionCard {
        TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text(title, modifier = Modifier.weight(1f), textAlign = TextAlign.Start, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(12.dp))
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title", modifier = Modifier.size(24.dp))
        }
        if (expanded) content()
    }
}

@Composable
private fun HelpText(text: String) {
    Text(text, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun HelpEntry(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        HelpText(description)
    }
}

@Composable
private fun HelpLink(title: String, url: String) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = { uriHandler.openUri(url) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentPadding = PaddingValues(0.dp)) {
        Text(title, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
        Spacer(Modifier.width(12.dp))
        Icon(Icons.Default.OpenInNew, contentDescription = "Open in browser", modifier = Modifier.size(20.dp))
    }
}
