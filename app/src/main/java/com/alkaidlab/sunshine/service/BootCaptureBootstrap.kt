package com.alkaidlab.sunshine.service

import android.app.ActivityOptions
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import com.alkaidlab.sunshine.ui.BootCaptureActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** Requests coalesce; foreign recording is observed, never stopped or repeatedly replaced. */
class BootCaptureBootstrap(private val context: Context, private val scope: CoroutineScope) {
    private enum class Reason { STARTUP, STREAM, FOREIGN_CAPTURE_ENDED }
    private var request: Deferred<Boolean>? = null // Main dispatcher only.
    private var foreignWatcher: Job? = null
    private var retryAfter = 0L

    companion object {
        @Volatile var pending = false
            private set
        private val state = MutableStateFlow("Waiting for the service to start")
        val status = state.asStateFlow()

        fun authorized(context: Context): Boolean {
            if (Build.VERSION.SDK_INT !in 29..33) return false
            return try {
                context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
                    "android:project_media", Process.myUid(), context.packageName
                ) == AppOpsManager.MODE_ALLOWED
            } catch (_: RuntimeException) { false }
        }

        suspend fun configure(context: Context) = withContext(Dispatchers.IO) {
            check(Build.VERSION.SDK_INT in 29..33) { "Confirmation-free boot screen recording is supported on Android 10–13" }
            if (PrivilegedShell.available()) {
                for (op in listOf("PROJECT_MEDIA", "SYSTEM_ALERT_WINDOW", "RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND")) {
                    check(PrivilegedShell.run(arrayOf("cmd", "appops", "set", "--user", "0", context.packageName, op, "allow")) != null) {
                        "Background authorization is incomplete. Check Shizuku and try again"
                    }
                }
                PrivilegedShell.run(arrayOf("cmd", "deviceidle", "whitelist", "+${context.packageName}"))
            }
            check(authorized(context) && Settings.canDrawOverlays(context)) {
                "Start and authorize Shizuku first. Complete background screen recording authorization once to enable this"
            }
        }
    }

    private fun enabled() = ServiceStartupSettings.read(context).instantConnect
    private fun runtime() = SunshineRuntimeManager.getInstance()
    private fun report(message: String) {
        state.value = message
        SunshineLogManager.log("AUTO_CAPTURE", message)
    }

    private suspend fun owner(): CaptureOwnership = withContext(Dispatchers.IO) {
        CaptureOwnership.parse(PrivilegedShell.run(arrayOf("dumpsys", "media_projection"), timeoutMs = 1200))
    }

    fun prepare(onFinished: () -> Unit = {}) {
        scope.launch(Dispatchers.Main.immediate) {
            try { acquire(Reason.STARTUP) } finally { onFinished() }
        }
    }

    /** Runs on the native launch Binder worker, without holding the runtime lock. */
    fun ensureForStream(): Boolean {
        if (runtime().getMediaProjection() != null) return true
        if (!enabled() || Looper.myLooper() == Looper.getMainLooper()) return false
        return try {
            runBlocking { withTimeout(10000) { withContext(Dispatchers.Main) { acquire(Reason.STREAM) } } }
        } catch (_: Exception) { false }
    }

    private suspend fun acquire(reason: Reason): Boolean {
        if (runtime().getMediaProjection() != null) {
            if (enabled()) report("Screen recording is ready; connect directly with Moonlight")
            return true
        }
        if (!enabled()) return false
        val existing = request
        if (existing?.isActive == true) return existing.await()
        if (SystemClock.elapsedRealtime() < retryAfter) return false
        val next = scope.async(Dispatchers.Main.immediate) { attempt(reason) }
        request = next
        return next.await()
    }

    private suspend fun attempt(reason: Reason): Boolean {
        if (!authorized(context) || !Settings.canDrawOverlays(context)) {
            report("The service is running. To connect on boot, complete background screen recording authorization again")
            return false
        }
        pending = true
        try {
            return withTimeout(if (reason == Reason.STARTUP) 60000L else 8000L) {
                runtime().engineReady.first { it }
                val keyguard = context.getSystemService(KeyguardManager::class.java)
                if (reason != Reason.STARTUP && keyguard.isDeviceLocked) {
                    report("The device is locked. Screen recording will resume automatically after unlocking")
                    return@withTimeout false
                }
                while (keyguard.isDeviceLocked) delay(500)
                if (!enabled()) return@withTimeout false
                val current = owner()
                if (current is CaptureOwnership.Active && current.packageName != context.packageName) {
                    report("Another screen casting tool is recording. Resume after it finishes")
                    watchForeignCapture()
                    return@withTimeout false
                }
                // Shizuku may not yet run at cold boot. Only that configured
                // initial attempt can proceed without a privileged owner query.
                if (current === CaptureOwnership.Unknown && reason != Reason.STARTUP) {
                    report("Unable to confirm screen recording usage. Wait for Shizuku to recover, then try streaming again")
                    return@withTimeout false
                }
                if (runtime().getMediaProjection() == null) {
                    report("Preparing screen recording in the background. No need to open the home screen")
                    context.startActivity(Intent(context, BootCaptureActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    }, ActivityOptions.makeBasic().setLaunchDisplayId(0).toBundle())
                    while (runtime().getMediaProjection() == null) delay(100)
                }
                report("Screen recording is ready; connect directly with Moonlight")
                true
            }
        } catch (error: Exception) {
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
            retryAfter = SystemClock.elapsedRealtime() + 5000
            report("The service is still running, but background screen recording has not resumed: ${error.javaClass.simpleName}")
            return false
        } finally { pending = false }
    }

    fun onCaptureLost() {
        scope.launch(Dispatchers.Main) {
            if (!enabled()) return@launch
            report("The screen recording session has ended. It will be requested again automatically the next time you stream")
            // An explicit system Stop must not cause a capture-restart loop.
            if (owner() is CaptureOwnership.Active) watchForeignCapture()
        }
    }

    private fun watchForeignCapture() {
        if (foreignWatcher?.isActive == true) return
        foreignWatcher = scope.launch(Dispatchers.Main) {
            while (enabled() && runtime().getMediaProjection() == null) {
                delay(2000)
                when (val current = owner()) {
                    CaptureOwnership.None -> {
                        acquire(Reason.FOREIGN_CAPTURE_ENDED)
                        return@launch
                    }
                    CaptureOwnership.Unknown -> {
                        report("Screen recording usage status is temporarily unavailable. Try again the next time you stream")
                        return@launch
                    }
                    is CaptureOwnership.Active -> if (current.packageName == context.packageName) return@launch
                }
            }
        }
    }
}
