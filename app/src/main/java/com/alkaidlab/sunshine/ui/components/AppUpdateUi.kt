package com.alkaidlab.sunshine.ui.components

import com.alkaidlab.sunshine.ui.i18n.Text

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.alkaidlab.sunshine.BuildConfig
import com.alkaidlab.sunshine.update.AppUpdater
import kotlinx.coroutines.launch

@Composable
fun AppUpdateCard() {
    val state by AppUpdater.state.collectAsState()
    SectionCard("Software update", Icons.Default.SystemUpdate) {
        Text("Current version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
        Text(state.message, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = { AppUpdater.open() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (state.ready) "Install downloaded update" else if (state.release != null) "View new version" else "Check for updates")
        }
        Text("Check the official website for updates at startup and periodically in the background, and notify you when one is found; download and install it in the app. Previous versions are available on GitHub.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun AppUpdateDialog() {
    val open by AppUpdater.dialogOpen.collectAsState()
    if (!open) return
    val context = LocalContext.current
    val state by AppUpdater.state.collectAsState()
    val scope = rememberCoroutineScope()
    var installing by remember { mutableStateOf(false) }
    fun install() {
        scope.launch {
            installing = true
            try {
                val file = AppUpdater.installationFile() ?: return@launch
                context.startActivity(com.alkaidlab.sunshine.update.UpdateInstaller.intent(context, file))
            } catch (e: Exception) { AppUpdater.installationError("Unable to open the installation screen: ${e.message}") }
            finally { installing = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) install()
        else AppUpdater.installationError("Allow Sunshine to install updates, then tap Install update.")
    }
    LaunchedEffect(Unit) { if (state.release == null) AppUpdater.checkNow() }
    AlertDialog(onDismissRequest = { AppUpdater.dismiss() },
        title = { Text(state.release?.let { "Sunshine ${it.tag}" } ?: "Software update") },
        text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Current version ${BuildConfig.VERSION_NAME}")
            Text(state.message)
            if (state.downloading) {
                if (state.progress >= 0) {
                    LinearProgressIndicator(progress = state.progress / 100f, modifier = Modifier.fillMaxWidth())
                    Text("${state.progress}%")
                } else LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(onClick = { AppUpdater.cancelDownload() }) { Text("Pause download and keep progress") }
            }
            state.release?.let { release ->
                val size = if (release.size > 0) " · ${"%.1f".format(release.size / 1048576.0)} MB" else ""
                Text("${release.name}$size${if (release.prerelease) " · Preview" else ""}", style = MaterialTheme.typography.bodySmall)
                if (release.notes.isNotBlank()) Text(release.notes)
            }
            if (state.ready) {
                Text("Installing will restart Sunshine and disconnect the current stream. If “Connect on boot” is enabled, the service will resume automatically after the update.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { AppUpdater.download(force = true) }) { Text("Download again") }
            }
        } },
        confirmButton = {
            Button(enabled = !state.checking && !state.downloading && !installing, onClick = {
                when {
                    state.ready -> {
                        if (context.packageManager.canRequestPackageInstalls()) install()
                        else try { permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))) }
                        catch (e: Exception) { AppUpdater.installationError("Unable to open installation authorization: ${e.message}") }
                    }
                    state.release != null -> AppUpdater.download()
                    else -> AppUpdater.checkNow()
                }
            }) { Text(when { installing -> "Verifying…"; state.ready -> "Install update"; state.downloading -> "Downloading…"; state.checking -> "Checking…"; state.release != null && state.downloadedBytes > 0 -> "Resume download"; state.release != null -> "Download update"; else -> "Check again" }) }
        },
        dismissButton = { TextButton(onClick = { AppUpdater.dismiss() }) { Text("Close") } })
}
