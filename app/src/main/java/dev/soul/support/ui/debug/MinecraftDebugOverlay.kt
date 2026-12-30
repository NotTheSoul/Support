package dev.soul.support.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.soul.support.BuildConfig
import dev.soul.support.core.debug.DebugTelemetry
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

private val F3Bg = Color(0x8A000000)
private val F3Text = Color(0xFFF0F2F5)
private val F3Muted = Color(0xFFD0D6DE)
private val F3Good = Color(0xFF7BE8A6)
private val F3Warn = Color(0xFFFFD180)
private val F3Bad = Color(0xFFFF8A8A)
private val F3Cyan = Color(0xFF9CD7FF)

/**
 * Click-through Minecraft F3-style debug overlay showing live FPS, frame times, jank %,
 * memory/native heap, CPU/threads, network telemetry, SSE state, display info, and current route.
 * Contains zero clickable or pointer-consuming modifiers so the app remains fully interactive underneath.
 */
@Composable
fun MinecraftDebugOverlay(
    telemetry: DebugTelemetry,
    currentRoute: String?,
    envLabel: String,
    streamState: StreamBannerState,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(telemetry) {
        telemetry.acquire()
        onDispose { telemetry.release() }
    }
    val snap by telemetry.snapshot.collectAsStateWithLifecycle()

    val fpsColor = when {
        snap.fps <= 0 -> F3Muted
        snap.fps >= (snap.refreshRateHz * 0.9f) -> F3Good
        snap.fps >= (snap.refreshRateHz * 0.65f) -> F3Warn
        else -> F3Bad
    }
    val memColor = when {
        snap.heapUsedPercent >= 85 -> F3Bad
        snap.heapUsedPercent >= 65 -> F3Warn
        else -> F3Good
    }
    val sseText = when (streamState) {
        StreamBannerState.Connected -> "OK"
        StreamBannerState.Idle -> "Idle"
        is StreamBannerState.Reconnecting -> "Retry(${streamState.retryInSeconds}s)"
        is StreamBannerState.Unavailable -> "Down"
    }
    val uptimeSec = snap.uptimeMs / 1000L
    val hh = uptimeSec / 3600L
    val mm = (uptimeSec % 3600L) / 60L
    val ss = uptimeSec % 60L
    val uptimeLabel = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)
    val routeShort = currentRoute?.substringBefore('?')?.ifBlank { "root" } ?: "root"

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 2.dp, start = 4.dp, end = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left column (Minecraft F3 style)
            Column(
                modifier = Modifier.weight(1.15f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                F3Line("Polyfrost ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", F3Cyan, bold = true)
                F3Line(
                    "${snap.fps} fps (${String.format(Locale.US, "%.1f", snap.avgFrameTimeMs)}/${String.format(Locale.US, "%.1f", snap.maxFrameTimeMs)}ms) ${snap.jankPercent}% jank",
                    fpsColor,
                )
                F3Line("R: $routeShort | $envLabel", F3Text)
                F3Line("SSE: $sseText | API: ${snap.apiRequests} (${snap.apiErrors} err)", F3Text)
                if (snap.apiRequests > 0) {
                    F3Line("Last: ${snap.lastEndpoint} ${snap.lastLatencyMs}ms", F3Muted)
                }
                F3Line("Disp: ${snap.displayWidthPx}x${snap.displayHeightPx} @${snap.refreshRateHz.toInt()}Hz ${snap.densityDpi}dpi", F3Muted)
                F3Line("Up: $uptimeLabel | PID: ${snap.pid}", F3Muted)
            }

            // Right column (Minecraft F3 hardware & memory style)
            Column(
                modifier = Modifier.weight(0.95f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                horizontalAlignment = Alignment.End,
            ) {
                F3Line("Android ${snap.androidRelease} (API ${snap.sdkInt})", F3Text)
                F3Line(
                    "Mem: ${snap.heapUsedPercent}% ${snap.heapUsedMb.toInt()}/${snap.heapMaxMb.toInt()}MB",
                    memColor,
                )
                F3Line("Alloc: ${snap.heapAllocPercent}% ${snap.heapTotalMb.toInt()}MB", F3Text)
                F3Line("Native: ${String.format(Locale.US, "%.1f", snap.nativeHeapMb)}MB", F3Text)
                F3Line("CPU: ${snap.cpuCores}c · ${snap.threadCount} thr", F3Muted)
                F3Line(snap.deviceName.take(22), F3Muted)
                F3Line("ABI: ${snap.abi}", F3Muted)
            }
        }
    }
}

@Composable
private fun F3Line(
    text: String,
    color: Color,
    bold: Boolean = false,
) {
    Text(
        text = text,
        color = color,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .background(F3Bg)
            .padding(horizontal = 3.dp, vertical = 0.5.dp),
    )
}
