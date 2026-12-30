package dev.soul.support.core.debug

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

data class PerfSnapshot(
    val fps: Int = 0,
    val avgFrameTimeMs: Float = 0f,
    val maxFrameTimeMs: Float = 0f,
    val jankPercent: Int = 0,
    val jankFrames: Int = 0,
    val totalFramesWindow: Int = 0,
    val frameBudgetMs: Float = 16.67f,
    val refreshRateHz: Float = 60f,
    val frameHistoryMs: List<Float> = emptyList(),
    val heapUsedMb: Float = 0f,
    val heapTotalMb: Float = 0f,
    val heapMaxMb: Float = 0f,
    val heapUsedPercent: Int = 0,
    val heapAllocPercent: Int = 0,
    val nativeHeapMb: Float = 0f,
    val threadCount: Int = 0,
    val cpuCores: Int = 0,
    val uptimeMs: Long = 0L,
    val pid: Int = Process.myPid(),
    val apiRequests: Int = 0,
    val apiErrors: Int = 0,
    val lastLatencyMs: Long = 0L,
    val avgLatencyMs: Long = 0L,
    val lastEndpoint: String = "—",
    val displayWidthPx: Int = 0,
    val displayHeightPx: Int = 0,
    val densityDpi: Int = 0,
    val androidRelease: String = Build.VERSION.RELEASE ?: "?",
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val deviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val abi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
)

/**
 * Lightweight runtime performance and telemetry monitor.
 * Only attaches Choreographer.FrameCallback when at least one observer (F3 overlay or Debug screen)
 * is actively visible, keeping normal runtime overhead effectively zero.
 */
class DebugTelemetry(private val context: Context) {
    private val processStartMs = SystemClock.elapsedRealtime()

    // Atomic network telemetry (safe to call from OkHttp worker threads; initialized before _snapshot)
    private val totalRequests = AtomicInteger(0)
    private val totalErrors = AtomicInteger(0)
    private val totalLatencyMs = AtomicLong(0L)
    private val lastLatencyMs = AtomicLong(0L)
    private val lastEndpoint = AtomicReference("—")

    private val _snapshot = MutableStateFlow(readStaticAndMemorySnapshot(emptyList(), 0, 0f, 0f, 0, 0))
    val snapshot: StateFlow<PerfSnapshot> = _snapshot.asStateFlow()

    // Choreographer state (main thread only)
    private var activeConsumers = 0
    private var running = false
    private var lastFrameNanos = 0L
    private var windowStartNanos = 0L
    private var windowFrames = 0
    private var windowJank = 0
    private var windowAccumNanos = 0L
    private var windowMaxNanos = 0L
    private val frameHistory = ArrayDeque<Float>(HISTORY_SIZE)

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val budgetMs = getFrameBudgetMs()
            if (lastFrameNanos != 0L) {
                val diffNanos = (frameTimeNanos - lastFrameNanos).coerceAtLeast(0L)
                val diffMs = diffNanos / 1_000_000f
                // Ignore long gaps (> 500ms) caused by app pause/idle
                if (diffMs < 500f) {
                    windowAccumNanos += diffNanos
                    windowFrames++
                    if (diffNanos > windowMaxNanos) windowMaxNanos = diffNanos
                    if (diffMs > budgetMs * 1.15f) windowJank++
                    if (frameHistory.size >= HISTORY_SIZE) frameHistory.removeFirst()
                    frameHistory.addLast(diffMs)
                }
            }
            if (windowStartNanos == 0L) windowStartNanos = frameTimeNanos
            lastFrameNanos = frameTimeNanos

            val elapsed = frameTimeNanos - windowStartNanos
            if (elapsed >= 500_000_000L) { // Refresh HUD every 0.5s for snappy F3 feel
                val fps = if (elapsed > 0L) {
                    ((windowFrames * 1_000_000_000.0) / elapsed).roundToInt()
                } else 0
                val avgMs = if (windowFrames > 0) (windowAccumNanos / windowFrames) / 1_000_000f else 0f
                val maxMs = windowMaxNanos / 1_000_000f
                val jankPct = if (windowFrames > 0) ((windowJank * 100f) / windowFrames).roundToInt() else 0
                _snapshot.value = readStaticAndMemorySnapshot(
                    history = frameHistory.toList(),
                    fps = fps,
                    avgFrameMs = avgMs,
                    maxFrameMs = maxMs,
                    jankFrames = windowJank,
                    windowFrames = windowFrames,
                    jankPct = jankPct,
                )
                windowStartNanos = frameTimeNanos
                windowFrames = 0
                windowJank = 0
                windowAccumNanos = 0L
                windowMaxNanos = 0L
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun recordNetworkCall(method: String, path: String, durationMs: Long, isError: Boolean) {
        totalRequests.incrementAndGet()
        if (isError) totalErrors.incrementAndGet()
        totalLatencyMs.addAndGet(durationMs.coerceAtLeast(0L))
        lastLatencyMs.set(durationMs.coerceAtLeast(0L))
        lastEndpoint.set("$method ${path.take(36)}")
    }

    fun acquire() {
        activeConsumers++
        if (!running && activeConsumers > 0) {
            running = true
            lastFrameNanos = 0L
            windowStartNanos = 0L
            windowFrames = 0
            windowJank = 0
            windowAccumNanos = 0L
            windowMaxNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun release() {
        activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
        if (activeConsumers == 0 && running) {
            running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    fun refreshNow() {
        val current = _snapshot.value
        _snapshot.value = readStaticAndMemorySnapshot(
            history = current.frameHistoryMs,
            fps = current.fps,
            avgFrameMs = current.avgFrameTimeMs,
            maxFrameMs = current.maxFrameTimeMs,
            jankFrames = current.jankFrames,
            windowFrames = current.totalFramesWindow,
            jankPct = current.jankPercent,
        )
    }

    private fun getRefreshRateHz(): Float {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val hz = display?.refreshRate ?: 60f
        return if (hz > 10f) hz else 60f
    }

    private fun getFrameBudgetMs(): Float = 1000f / getRefreshRateHz()

    private fun readStaticAndMemorySnapshot(
        history: List<Float>,
        fps: Int,
        avgFrameMs: Float,
        maxFrameMs: Float,
        jankFrames: Int,
        windowFrames: Int,
        jankPct: Int = 0,
    ): PerfSnapshot {
        val rt = Runtime.getRuntime()
        val totalBytes = rt.totalMemory().toFloat()
        val usedBytes = (rt.totalMemory() - rt.freeMemory()).toFloat().coerceAtLeast(0f)
        val maxBytes = rt.maxMemory().toFloat().coerceAtLeast(1f)
        val mb = 1024f * 1024f
        val nativeMb = Debug.getNativeHeapAllocatedSize() / mb
        val dmMetrics = context.resources.displayMetrics
        val hz = getRefreshRateHz()
        val reqs = totalRequests.get()
        val avgLat = if (reqs > 0) totalLatencyMs.get() / reqs else 0L

        return PerfSnapshot(
            fps = fps,
            avgFrameTimeMs = avgFrameMs,
            maxFrameTimeMs = maxFrameMs,
            jankPercent = jankPct,
            jankFrames = jankFrames,
            totalFramesWindow = windowFrames,
            frameBudgetMs = 1000f / hz,
            refreshRateHz = hz,
            frameHistoryMs = history,
            heapUsedMb = usedBytes / mb,
            heapTotalMb = totalBytes / mb,
            heapMaxMb = maxBytes / mb,
            heapUsedPercent = ((usedBytes / maxBytes) * 100f).roundToInt().coerceIn(0, 100),
            heapAllocPercent = ((totalBytes / maxBytes) * 100f).roundToInt().coerceIn(0, 100),
            nativeHeapMb = nativeMb,
            threadCount = Thread.activeCount(),
            cpuCores = rt.availableProcessors(),
            uptimeMs = (SystemClock.elapsedRealtime() - processStartMs).coerceAtLeast(0L),
            pid = Process.myPid(),
            apiRequests = reqs,
            apiErrors = totalErrors.get(),
            lastLatencyMs = lastLatencyMs.get(),
            avgLatencyMs = avgLat,
            lastEndpoint = lastEndpoint.get(),
            displayWidthPx = dmMetrics.widthPixels,
            displayHeightPx = dmMetrics.heightPixels,
            densityDpi = dmMetrics.densityDpi,
        )
    }

    companion object {
        private const val HISTORY_SIZE = 42
    }
}
