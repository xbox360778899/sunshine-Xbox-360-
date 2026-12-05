package com.alkaidlab.sunshine.ui.screens

import com.alkaidlab.sunshine.ui.i18n.Text

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alkaidlab.sunshine.controller.*
import com.alkaidlab.sunshine.ui.components.*
import com.alkaidlab.sunshine.ui.theme.*
import java.util.Locale

@Composable
fun ControllerTestScreen(onBack: () -> Unit) {
    val status by ControllerAdapter.status.collectAsState()
    val live by ControllerAdapter.live.collectAsState()
    val trace by ControllerAdapter.trace.collectAsState()
    var mouseProbe by remember { mutableStateOf(MouseProbe()) }
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { ControllerAdapter.refreshLive() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) { Icon(Icons.Default.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back to Lab") }
            PageHeader("Controller Test", "View modes, inputs, and triggered actions in real time")
        }
        item { SectionCard("Adapter Status", Icons.Default.SportsEsports) {
            Text(if (status.ready) "Taking over" else if (status.running) "Waiting for input service" else "Sunshine service is not running", style = MaterialTheme.typography.titleLarge)
            Text(status.detail, color = TextSecondary)
            Text("Control hierarchy navigation: ${if (status.systemNavigation) "Connected" else "Disconnected"}\nRT ring source: ${status.frequentAppsSource}", color = TextSecondary)
            Text("Mouse injection: ${status.mouseInjection}", color = TextSecondary)
            if (status.focusedControl.isNotBlank() || status.navigationResult.isNotBlank()) Text("Current focus: ${status.focusedControl}\n${status.navigationResult}", color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControllerMode.values().forEach { mode -> OutlinedButton(onClick = { ControllerAdapter.mode(mode) }, enabled = status.ready) { Text(mode.title) } }
            }
            Text("L3: Navigation ⇄ Mouse　R3: System Mapping ⇄ Native Game\nHome: Restore system mapping and go to Home", color = TextSecondary)
            Text("LB / RB: Switch parent menu\nLT / RT: Press to open Quick Actions / Frequent Apps ring\nHold to keep open, select with either stick; release the trigger to activate, release while centered to cancel", color = TextSecondary)
            Text("Physical input reports: ${status.physicalReports}　Kernel → mapping: ${status.kernelToMapperMs?.let { "$it ms" } ?: "Waiting for input"}　Max: ${status.maxKernelToMapperMs?.let { "$it ms" } ?: "—"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("Timing includes only host kernel events through mapping processing; it excludes Bluetooth, streaming network, game processing, and display.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } }
        if (live.isEmpty()) item { Text("Connect a controller or use the Moonlight client to see live status here.", color = TextSecondary) }
        item { SectionCard("Mouse Click Test", Icons.Default.Mouse) {
            Text("Press L3 to enter mouse mode, then move the left stick to the test area below and press A, B, or both at once. The numbers come from Android MotionEvent events actually received by the test area.", color = TextSecondary)
            val padColor = MaterialTheme.colorScheme.primaryContainer.toArgb()
            val labelColor = MaterialTheme.colorScheme.onPrimaryContainer.toArgb()
            AndroidView(factory = { context -> MouseEventProbeView(context) { event, channel ->
                mouseProbe = mouseProbe.record(event, channel)
            } }, update = { it.setColors(padColor, labelColor) }, modifier = Modifier.fillMaxWidth().height(110.dp))
            Text("Primary button down / up: ${mouseProbe.primaryPresses} / ${mouseProbe.primaryReleases}　Secondary button down / up: ${mouseProbe.secondaryPresses} / ${mouseProbe.secondaryReleases}", color = TextSecondary)
            Text("Mouse DOWN / UP: ${mouseProbe.downs} / ${mouseProbe.ups}　Touchscreen taps: ${mouseProbe.touchTaps}", color = TextSecondary)
            Text("Most recent event: ${mouseProbe.lastEvent}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } }
        items(live, key = { it.id }) { controller -> SectionCard(controller.name, Icons.Default.Gamepad) {
            Text("Current mode: ${controller.mode.title}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 380.dp) 4 else 5
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in ControllerButtons.tokens.entries.toList().chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (mask, label) ->
                    val active = controller.sample.buttons and mask != 0
                    Box(Modifier.weight(1f).background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(9.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 12.sp, maxLines = 1, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
            }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StickIndicator("Left stick", controller.sample.lx, controller.sample.ly)
                StickIndicator("Right stick", controller.sample.rx, controller.sample.ry)
            }
            Text(String.format(Locale.ROOT, "LT %.2f     RT %.2f", controller.sample.lt, controller.sample.rt), color = TextSecondary)
        } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recently Triggered Actions", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = ControllerAdapter::clearTrace) { Text("Clear History") }
        } }
        if (trace.isEmpty()) item { Text("Press a button, move a stick, or switch modes to start testing.", color = TextSecondary) }
        items(trace.asReversed()) { event ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${event.input} → ${event.operation}", style = MaterialTheme.typography.titleMedium)
                    Text("${event.device} · ${event.mode?.title ?: "System"} · Elapsed ${event.time / 1000}.${(event.time % 1000).toString().padStart(3, '0')} s", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

private data class MouseProbe(
    val primaryPresses: Int = 0, val primaryReleases: Int = 0,
    val secondaryPresses: Int = 0, val secondaryReleases: Int = 0,
    val downs: Int = 0, val ups: Int = 0, val touchTaps: Int = 0,
    val lastEvent: String = "Waiting for mouse or touch events",
) {
    fun record(event: MotionEvent, channel: String): MouseProbe {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_MOVE) return this
        val mouse = event.isFromSource(InputDevice.SOURCE_MOUSE)
        val button = event.actionButton
        val actionName = when (action) {
            MotionEvent.ACTION_DOWN -> "DOWN"
            MotionEvent.ACTION_UP -> "UP"
            MotionEvent.ACTION_BUTTON_PRESS -> "BUTTON_PRESS"
            MotionEvent.ACTION_BUTTON_RELEASE -> "BUTTON_RELEASE"
            MotionEvent.ACTION_CANCEL -> "CANCEL"
            else -> "action=$action"
        }
        val buttonName = when (button) { MotionEvent.BUTTON_PRIMARY -> "Primary"; MotionEvent.BUTTON_SECONDARY -> "Secondary"; else -> "$button" }
        return copy(
            primaryPresses = primaryPresses + if (mouse && action == MotionEvent.ACTION_BUTTON_PRESS && button == MotionEvent.BUTTON_PRIMARY) 1 else 0,
            primaryReleases = primaryReleases + if (mouse && action == MotionEvent.ACTION_BUTTON_RELEASE && button == MotionEvent.BUTTON_PRIMARY) 1 else 0,
            secondaryPresses = secondaryPresses + if (mouse && action == MotionEvent.ACTION_BUTTON_PRESS && button == MotionEvent.BUTTON_SECONDARY) 1 else 0,
            secondaryReleases = secondaryReleases + if (mouse && action == MotionEvent.ACTION_BUTTON_RELEASE && button == MotionEvent.BUTTON_SECONDARY) 1 else 0,
            downs = downs + if (mouse && action == MotionEvent.ACTION_DOWN) 1 else 0,
            ups = ups + if (mouse && action == MotionEvent.ACTION_UP) 1 else 0,
            touchTaps = touchTaps + if (!mouse && action == MotionEvent.ACTION_UP) 1 else 0,
            lastEvent = "$channel · ${if (mouse) "Mouse" else "Touchscreen"} $actionName · actionButton=$buttonName · buttons=${event.buttonState}",
        )
    }
}

private class MouseEventProbeView(context: Context, private val onEvent: (MotionEvent, String) -> Unit) : View(context) {
    private val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    private var fillColor = android.graphics.Color.DKGRAY
    private var labelColor = android.graphics.Color.WHITE
    init { isClickable = true; contentDescription = "Mouse Button Input Test Area" }
    fun setColors(fill: Int, label: Int) { fillColor = fill; labelColor = label; invalidate() }
    override fun onDraw(canvas: AndroidCanvas) {
        paint.color = fillColor
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 12f * resources.displayMetrics.density, 12f * resources.displayMetrics.density, paint)
        paint.color = labelColor
        paint.textAlign = AndroidPaint.Align.CENTER
        paint.textSize = 18f * resources.displayMetrics.scaledDensity
        val baseline = height / 2f - (paint.ascent() + paint.descent()) / 2f
        canvas.drawText("A: Primary · B: Secondary", width / 2f, baseline, paint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        onEvent(event, "onTouchEvent")
        if (!event.isFromSource(InputDevice.SOURCE_MOUSE) && event.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS || event.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE) {
            onEvent(event, "onGenericMotionEvent")
            return true
        }
        return super.onGenericMotionEvent(event)
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}

@Composable private fun StickIndicator(label: String, x: Float, y: Float) {
    val color = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(100.dp).padding(10.dp)) {
            val radius = size.minDimension / 2
            drawCircle(outline, radius, style = Stroke(2.dp.toPx()))
            drawLine(outline, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y))
            drawLine(outline, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius))
            drawCircle(color, 7.dp.toPx(), Offset(center.x + x * radius * .8f, center.y + y * radius * .8f))
        }
        Text(label)
        Text(String.format(Locale.ROOT, "X %+.2f  Y %+.2f", x, y), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
