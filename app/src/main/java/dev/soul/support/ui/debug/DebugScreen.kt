package dev.soul.support.ui.debug

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.soul.support.BuildConfig
import dev.soul.support.core.debug.AppLogcatManager
import dev.soul.support.core.debug.DebugTelemetry
import dev.soul.support.core.debug.LogEntry
import dev.soul.support.core.debug.LogLevel
import dev.soul.support.core.debug.PasteUploadResult
import dev.soul.support.core.debug.PerfSnapshot
import dev.soul.support.core.debug.SavedLogFile
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.ExpressiveConnectedToggle
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveIconCircle
import dev.soul.support.ui.theme.JetBrainsMonoFontFamily
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class DebugTab(val label: String) {
    PERF("Perf"),
    LOGCAT("Logcat"),
    DEVICE("Device"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugScreen(
    telemetry: DebugTelemetry,
    logcatManager: AppLogcatManager,
    envLabel: String,
    streamState: StreamBannerState,
    debugOverlayEnabled: Boolean,
    logWordWrap: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleWordWrap: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(DebugTab.PERF) }

    DisposableEffect(telemetry) {
        telemetry.acquire()
        onDispose { telemetry.release() }
    }
    LaunchedEffect(Unit) {
        logcatManager.startCapture()
        logcatManager.refreshSavedFiles()
        while (true) {
            telemetry.refreshNow()
            delay(1000L)
        }
    }

    val snap by telemetry.snapshot.collectAsStateWithLifecycle()
    val entries by logcatManager.entries.collectAsStateWithLifecycle()
    val capturing by logcatManager.isCapturing.collectAsStateWithLifecycle()
    val savedFiles by logcatManager.savedFiles.collectAsStateWithLifecycle()
    val captureError by logcatManager.lastError.collectAsStateWithLifecycle()

    var uploadedUrl by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }

    fun buildSummaryHeader(): String = buildString {
        appendLine("Environment: $envLabel | SSE: ${streamState::class.simpleName}")
        appendLine(
            "FPS: ${snap.fps} @ ${snap.refreshRateHz.toInt()}Hz | Frame: ${String.format(Locale.US, "%.1f", snap.avgFrameTimeMs)}ms avg, ${String.format(Locale.US, "%.1f", snap.maxFrameTimeMs)}ms max | Jank: ${snap.jankPercent}%",
        )
        appendLine(
            "Heap: ${snap.heapUsedMb.toInt()}/${snap.heapMaxMb.toInt()}MB (${snap.heapUsedPercent}%) | Native: ${String.format(Locale.US, "%.1f", snap.nativeHeapMb)}MB | Threads: ${snap.threadCount}",
        )
        append("API: ${snap.apiRequests} reqs, ${snap.apiErrors} err, ${snap.avgLatencyMs}ms avg")
    }

    fun uploadLogs(overrideText: String? = null) {
        if (uploading) return
        uploading = true
        scope.launch {
            when (val r = logcatManager.uploadToPastesDev(buildSummaryHeader(), overrideText)) {
                is PasteUploadResult.Ok -> {
                    uploadedUrl = r.url
                    copyText(context, "Pastes.dev URL", r.url)
                    onShowMessage("Uploaded to Pastes.dev (link copied)")
                }
                is PasteUploadResult.Err -> onShowMessage(r.message)
            }
            uploading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("debug_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        "Debug & logs",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                actions = {
                    IconButton(
                        onClick = { onToggleOverlay(!debugOverlayEnabled) },
                        modifier = Modifier.testTag("debug_overlay_quick_toggle"),
                    ) {
                        Icon(
                            Icons.Default.Layers,
                            contentDescription = "Toggle F3 overlay",
                            tint = if (debugOverlayEnabled) MaterialTheme.colorScheme.primary else SupportTheme.colors.mutedInk,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ExpressiveConnectedToggle(
                items = DebugTab.entries,
                selectedItem = activeTab,
                label = { it.label },
                onSelect = { activeTab = it },
                testTagPrefix = "debug_tab",
                modifier = Modifier.padding(
                    horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                    vertical = 8.dp,
                ),
            )

            uploadedUrl?.let { url ->
                PasteLinkBanner(
                    url = url,
                    onCopy = {
                        copyText(context, "Pastes.dev URL", url)
                        onShowMessage("Link copied")
                    },
                    onOpen = { onOpenUrl(url) },
                    onShare = { shareText(context, "Polyfrost Support logs", url) },
                    onDismiss = { uploadedUrl = null },
                    modifier = Modifier.padding(
                        horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                        vertical = 4.dp,
                    ),
                )
            }

            when (activeTab) {
                DebugTab.PERF -> PerfTabContent(
                    snap = snap,
                    streamState = streamState,
                    debugOverlayEnabled = debugOverlayEnabled,
                    onToggleOverlay = onToggleOverlay,
                    onRequestGc = {
                        Runtime.getRuntime().gc()
                        telemetry.refreshNow()
                        onShowMessage("Requested GC cycle")
                    },
                )
                DebugTab.LOGCAT -> LogcatTabContent(
                    entries = entries,
                    capturing = capturing,
                    captureError = captureError,
                    logWordWrap = logWordWrap,
                    uploading = uploading,
                    onToggleWordWrap = onToggleWordWrap,
                    onUpload = { uploadLogs() },
                    onSave = {
                        scope.launch {
                            logcatManager.saveSnapshot(buildSummaryHeader())
                                .onSuccess { f -> onShowMessage("Saved ${f.name} (${formatBytes(f.sizeBytes)})") }
                                .onFailure { e -> onShowMessage("Save failed: ${e.message}") }
                        }
                    },
                    onShare = {
                        val txt = logcatManager.buildExportText(buildSummaryHeader(), entries)
                        shareText(context, "Polyfrost Support runtime log", txt)
                    },
                    onClear = {
                        logcatManager.clear()
                        onShowMessage("Logs cleared")
                    },
                )
                DebugTab.DEVICE -> DeviceTabContent(
                    snap = snap,
                    envLabel = envLabel,
                    savedFiles = savedFiles,
                    uploading = uploading,
                    onUploadFile = { file ->
                        val text = logcatManager.readSavedFile(file.absolutePath)
                        if (text != null) uploadLogs(overrideText = text)
                        else onShowMessage("Could not read ${file.name}")
                    },
                    onDeleteSaved = {
                        logcatManager.deleteSavedFiles()
                        onShowMessage("Deleted saved log snapshots")
                    },
                )
            }
        }
    }
}

@Composable
private fun PerfTabContent(
    snap: PerfSnapshot,
    streamState: StreamBannerState,
    debugOverlayEnabled: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestGc: () -> Unit,
) {
    val sem = SupportTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val warn = sem.noteInk
    val bad = sem.dangerInk
    val good = sem.successInk

    val sseLabel = when (streamState) {
        StreamBannerState.Connected -> "Connected"
        StreamBannerState.Idle -> "Idle"
        is StreamBannerState.Reconnecting -> "Reconnecting (${streamState.retryInSeconds}s)"
        is StreamBannerState.Unavailable -> "Unavailable"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = ExpressiveDimens.ScreenHorizontalPadding,
            vertical = 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // F3 Overlay toggle card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                    .background(sem.surfaceAlt)
                    .heightIn(min = 66.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveIconCircle(
                    icon = Icons.Default.Layers,
                    backgroundColor = sem.selectedSurface,
                    iconTint = primary,
                    sizeDp = 38.dp,
                    iconSizeDp = 19.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "On-screen F3 debug overlay",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "Show live FPS, memory & telemetry across every screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.mutedInk,
                    )
                }
                Switch(
                    checked = debugOverlayEnabled,
                    onCheckedChange = onToggleOverlay,
                    modifier = Modifier.testTag("debug_f3_overlay_switch"),
                )
            }
        }

        // Slate-blue FPS hero card with frame-time sparkline
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.HeroRadius))
                    .background(sem.selectedSurface)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${snap.fps}",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = primary,
                        )
                        Text(
                            text = "FPS",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    StatusBadge(
                        text = "${snap.jankPercent}% jank",
                        tone = when {
                            snap.jankPercent >= 15 -> Tone.DANGER
                            snap.jankPercent >= 5 -> Tone.NOTE
                            else -> Tone.SUCCESS
                        },
                    )
                }
                Text(
                    text = "Avg ${String.format(Locale.US, "%.1f", snap.avgFrameTimeMs)} ms · Max ${String.format(Locale.US, "%.1f", snap.maxFrameTimeMs)} ms · Budget ${String.format(Locale.US, "%.1f", snap.frameBudgetMs)} ms (${snap.refreshRateHz.toInt()} Hz)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = sem.mutedInk,
                )
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    val data = snap.frameHistoryMs
                    if (data.isEmpty()) return@Canvas
                    val maxBar = maxOf(snap.frameBudgetMs * 2.2f, data.maxOrNull() ?: 16.67f)
                    val gap = 4f
                    val barW = ((size.width - gap * (data.size - 1)) / data.size).coerceAtLeast(3f)
                    data.forEachIndexed { i, ms ->
                        val h = ((ms / maxBar) * size.height).coerceIn(4f, size.height)
                        val color = when {
                            ms > snap.frameBudgetMs * 1.5f -> bad
                            ms > snap.frameBudgetMs * 1.1f -> warn
                            else -> good
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(i * (barW + gap), size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                    // Budget reference line
                    val budgetY = size.height - (snap.frameBudgetMs / maxBar) * size.height
                    drawLine(
                        color = primary.copy(alpha = 0.65f),
                        start = Offset(0f, budgetY),
                        end = Offset(size.width, budgetY),
                        strokeWidth = 2f,
                    )
                }
            }
        }

        // Memory card
        item {
            SectionHeader("Memory")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                    .background(sem.surfaceAlt)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "JVM Heap (${snap.heapUsedPercent}%)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "${snap.heapUsedMb.toInt()} / ${snap.heapMaxMb.toInt()} MB",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontFeatureSettings = "tnum",
                        ),
                        color = primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((snap.heapUsedPercent / 100f).coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    snap.heapUsedPercent >= 85 -> bad
                                    snap.heapUsedPercent >= 65 -> warn
                                    else -> primary
                                },
                            ),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Allocated: ${snap.heapTotalMb.toInt()} MB (${snap.heapAllocPercent}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.mutedInk,
                    )
                    Text(
                        "Native: ${String.format(Locale.US, "%.1f", snap.nativeHeapMb)} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.mutedInk,
                    )
                }
                SecondaryPillButton(
                    text = "Run garbage collection",
                    icon = Icons.Default.Memory,
                    onClick = onRequestGc,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Network & SSE
        item {
            SectionHeader("Network & SSE")
            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                SettingsListRow(
                    title = "SSE stream",
                    subtitle = sseLabel,
                    icon = Icons.Default.NetworkCheck,
                    tone = if (streamState is StreamBannerState.Connected) Tone.SUCCESS else Tone.NOTE,
                    groupIndex = 0,
                    groupCount = 3,
                )
                SettingsListRow(
                    title = "API calls & errors",
                    subtitle = "${snap.apiRequests} total · ${snap.apiErrors} errors",
                    icon = Icons.Default.Speed,
                    tone = if (snap.apiErrors > 0) Tone.DANGER else Tone.INFO,
                    groupIndex = 1,
                    groupCount = 3,
                )
                SettingsListRow(
                    title = "Latency & last endpoint",
                    subtitle = "Avg ${snap.avgLatencyMs}ms · Last ${snap.lastLatencyMs}ms (${snap.lastEndpoint})",
                    icon = Icons.Default.BugReport,
                    tone = Tone.NEUTRAL,
                    groupIndex = 2,
                    groupCount = 3,
                )
            }
        }

        item {
            val uptimeSec = snap.uptimeMs / 1000L
            val uptimeLabel = String.format(Locale.US, "%02d:%02d:%02d", uptimeSec / 3600L, (uptimeSec % 3600L) / 60L, uptimeSec % 60L)
            SectionHeader("Runtime")
            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                SettingsListRow("Threads & CPU", "${snap.threadCount} active threads · ${snap.cpuCores} cores", icon = Icons.Default.Memory, tone = Tone.INFO, groupIndex = 0, groupCount = 2)
                SettingsListRow("Process", "PID ${snap.pid} · Uptime $uptimeLabel", icon = Icons.Default.PhoneAndroid, tone = Tone.NEUTRAL, groupIndex = 1, groupCount = 2)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LogcatTabContent(
    entries: List<LogEntry>,
    capturing: Boolean,
    captureError: String?,
    logWordWrap: Boolean,
    uploading: Boolean,
    onToggleWordWrap: (Boolean) -> Unit,
    onUpload: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onClear: () -> Unit,
) {
    val sem = SupportTheme.colors
    var query by remember { mutableStateOf("") }
    var minLevel by remember { mutableStateOf<LogLevel?>(null) }
    val listState = rememberLazyListState()

    val filtered = remember(entries, query, minLevel) {
        entries.filter { e ->
            val levelOk = minLevel == null || e.level.ordinal >= minLevel!!.ordinal
            val queryOk = query.isBlank() || e.raw.contains(query, ignoreCase = true)
            levelOk && queryOk
        }
    }

    LaunchedEffect(filtered.size) {
        if (filtered.isNotEmpty() && query.isBlank()) {
            listState.scrollToItem(filtered.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search pill + wrap toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding)
                .padding(top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(sem.surfaceAlt)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = sem.mutedInk, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Filter logcat…", style = MaterialTheme.typography.bodyMedium, color = sem.mutedInk)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onBackground),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = sem.mutedInk, modifier = Modifier.size(16.dp))
                    }
                }
            }
            IconButton(onClick = { onToggleWordWrap(!logWordWrap) }) {
                Icon(
                    Icons.Default.WrapText,
                    contentDescription = "Toggle word wrap",
                    tint = if (logWordWrap) MaterialTheme.colorScheme.primary else sem.mutedInk,
                )
            }
        }

        // Level filter row + live capture badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(
                text = if (capturing) "Live · ${filtered.size}" else "${filtered.size} lines",
                tone = if (capturing) Tone.SUCCESS else Tone.NEUTRAL,
                compact = true,
            )
            val options: List<Pair<LogLevel?, String>> = listOf(
                null to "All",
                LogLevel.DEBUG to "D+",
                LogLevel.INFO to "I+",
                LogLevel.WARN to "W+",
                LogLevel.ERROR to "E",
            )
            options.forEach { (lvl, label) ->
                val selected = minLevel == lvl
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) MaterialTheme.colorScheme.primary else sem.surfaceAlt)
                        .clickable(role = Role.RadioButton) { minLevel = lvl }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        if (captureError != null) {
            Text(
                captureError,
                style = MaterialTheme.typography.labelSmall,
                color = sem.noteInk,
                modifier = Modifier.padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 2.dp),
            )
        }

        // Monospace log viewer
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(sem.surfaceAlt),
        ) {
            if (filtered.isEmpty()) {
                EmptyOrErrorPane(
                    title = "No log lines",
                    subtitle = "Runtime logs for this app appear here automatically.",
                    icon = Icons.Default.BugReport,
                    tone = Tone.INFO,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!logWordWrap) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            LogLevel.ERROR -> sem.dangerInk
                            LogLevel.WARN -> sem.noteInk
                            LogLevel.INFO -> MaterialTheme.colorScheme.onBackground
                            LogLevel.DEBUG -> MaterialTheme.colorScheme.primary
                            LogLevel.VERBOSE -> sem.mutedInk
                        }
                        Text(
                            text = entry.raw,
                            color = color,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            softWrap = logWordWrap,
                        )
                    }
                }
            }
        }

        // Bottom actions: Upload to Pastes.dev, Save, Share, Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryPillButton(
                text = if (uploading) "Uploading…" else "Pastes.dev",
                icon = if (uploading) null else Icons.Default.CloudUpload,
                enabled = !uploading && entries.isNotEmpty(),
                onClick = onUpload,
                testTag = "debug_upload_pastes_button",
                modifier = Modifier.weight(1.35f),
            )
            IconButton(
                onClick = onSave,
                enabled = entries.isNotEmpty(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(sem.surfaceAlt)
                    .testTag("debug_save_log_button"),
            ) {
                Icon(Icons.Default.Save, contentDescription = "Save log snapshot", tint = MaterialTheme.colorScheme.onBackground)
            }
            IconButton(
                onClick = onShare,
                enabled = entries.isNotEmpty(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(sem.surfaceAlt),
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share logs", tint = MaterialTheme.colorScheme.onBackground)
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(sem.surfaceAlt),
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Clear logs", tint = sem.dangerInk)
            }
        }
    }
}

@Composable
private fun DeviceTabContent(
    snap: PerfSnapshot,
    envLabel: String,
    savedFiles: List<SavedLogFile>,
    uploading: Boolean,
    onUploadFile: (SavedLogFile) -> Unit,
    onDeleteSaved: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = ExpressiveDimens.ScreenHorizontalPadding,
            vertical = 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
    ) {
        item {
            SectionHeader("App & device")
        }
        item {
            SettingsListRow("App", "${BuildConfig.APPLICATION_ID} · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", icon = Icons.Default.BugReport, tone = Tone.INFO, groupIndex = 0, groupCount = 4)
        }
        item {
            SettingsListRow("Environment", envLabel, icon = Icons.Default.NetworkCheck, tone = Tone.SUCCESS, groupIndex = 1, groupCount = 4)
        }
        item {
            SettingsListRow("Device", "${snap.deviceName} · Android ${snap.androidRelease} (API ${snap.sdkInt}) · ${snap.abi}", icon = Icons.Default.PhoneAndroid, tone = Tone.NEUTRAL, groupIndex = 2, groupCount = 4)
        }
        item {
            SettingsListRow("Display", "${snap.displayWidthPx}×${snap.displayHeightPx} · ${snap.refreshRateHz.toInt()} Hz · ${snap.densityDpi} dpi", icon = Icons.Default.Speed, tone = Tone.FROST, groupIndex = 3, groupCount = 4)
        }

        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader(
                title = "Saved log files (${savedFiles.size})",
                actionLabel = if (savedFiles.size > 1) "Clean old" else null,
                onAction = if (savedFiles.size > 1) onDeleteSaved else null,
            )
        }
        if (savedFiles.isEmpty()) {
            item {
                SettingsListRow("No saved snapshots", "Tap Save in the Logcat tab to write a file.", icon = Icons.Default.Save, tone = Tone.NEUTRAL)
            }
        } else {
            itemsIndexed(savedFiles, key = { _, f -> f.absolutePath }) { idx, file ->
                SettingsListRow(
                    title = file.name,
                    subtitle = "${formatBytes(file.sizeBytes)} · Tap to upload to Pastes.dev",
                    icon = Icons.Default.CloudUpload,
                    tone = Tone.INFO,
                    groupIndex = idx,
                    groupCount = savedFiles.size,
                    trailing = if (uploading) {
                        { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                    } else null,
                    onClick = if (!uploading) ({ onUploadFile(file) }) else null,
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PasteLinkBanner(
    url: String,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = SupportTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(sem.successSurface)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Uploaded to Pastes.dev",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = sem.successInk,
            )
            Text(
                url,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy link", tint = sem.successInk, modifier = Modifier.size(17.dp))
        }
        IconButton(onClick = onOpen, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open link", tint = sem.successInk, modifier = Modifier.size(17.dp))
        }
        IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Share, contentDescription = "Share link", tint = sem.successInk, modifier = Modifier.size(17.dp))
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = sem.mutedInk, modifier = Modifier.size(16.dp))
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}
