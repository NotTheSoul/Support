package dev.soul.support.core.debug

import android.content.Context
import android.os.Build
import android.os.Process
import dev.soul.support.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class LogLevel(val code: Char, val label: String) {
    VERBOSE('V', "V"),
    DEBUG('D', "D"),
    INFO('I', "I"),
    WARN('W', "W"),
    ERROR('E', "E"),
    ;

    companion object {
        fun fromLine(line: String): LogLevel {
            // Matches threadtime format: "MM-DD HH:MM:SS.mmm PID TID L TAG: msg"
            val parts = line.trimStart().split(WS_SPLIT, limit = 6)
            val token = parts.getOrNull(4)?.firstOrNull()
            return when (token) {
                'E', 'F' -> ERROR
                'W' -> WARN
                'I' -> INFO
                'D' -> DEBUG
                'V' -> VERBOSE
                else -> INFO
            }
        }
    }
}

data class LogEntry(
    val id: Long,
    val raw: String,
    val level: LogLevel,
)

data class SavedLogFile(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

sealed interface PasteUploadResult {
    data class Ok(val key: String, val url: String) : PasteUploadResult
    data class Err(val message: String) : PasteUploadResult
}

private val WS_SPLIT = Regex("""\s+""")
private val BEARER_REDACT_REGEX = Regex("""(?i)(Bearer\s+)[A-Za-z0-9._\-+/=]+""")
private val AUTH_HEADER_REDACT_REGEX = Regex("""(?i)((?:Authorization|Cookie|Set-Cookie|X-Api-Key)\s*[:=]\s*)[^\r\n,;]+""")
private val FILE_STAMP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)
    .withZone(ZoneId.systemDefault())
private val LINE_STAMP_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS", Locale.US)
    .withZone(ZoneId.systemDefault())

/**
 * Captures the app's own runtime logcat (`--pid=<pid>`, requires zero READ_LOGS permission),
 * keeps a bounded in-memory ring buffer, persists rotating logs to app-private storage,
 * scrubs sensitive auth headers/tokens, and uploads snapshots to Pastes.dev (lucko/paste API).
 */
class AppLogcatManager(
    context: Context,
    private val publicHttpClient: OkHttpClient,
) {
    private val logsDir = File(context.filesDir, "logs").apply { mkdirs() }
    private val liveLogFile = File(logsDir, "runtime_logcat.log")
    private val oldLogFile = File(logsDir, "runtime_logcat.old.log")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var logcatProcess: java.lang.Process? = null

    private val bufferLock = Any()
    private val ringBuffer = ArrayDeque<LogEntry>(MAX_LINES + 16)
    private var nextId = 1L
    private var flushCounter = 0

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _savedFiles = MutableStateFlow<List<SavedLogFile>>(emptyList())
    val savedFiles: StateFlow<List<SavedLogFile>> = _savedFiles.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    init {
        refreshSavedFiles()
        appendInternal(LogLevel.INFO, "PolyfrostDebug", "Runtime logcat manager initialized (PID ${Process.myPid()})")
    }

    fun startCapture() {
        if (captureJob?.isActive == true) return
        _lastError.value = null
        captureJob = scope.launch {
            _isCapturing.value = true
            try {
                // Seed buffer with recent own-PID history first, then stream live
                val pid = Process.myPid().toString()
                val proc = ProcessBuilder("logcat", "-v", "threadtime", "--pid=$pid", "-T", "250")
                    .redirectErrorStream(true)
                    .start()
                logcatProcess = proc
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        if (line.isNotBlank() && !line.startsWith("--------- beginning of")) {
                            recordLine(line)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _lastError.value = "Logcat stream unavailable: ${e.message ?: e::class.java.simpleName}"
                    appendInternal(LogLevel.WARN, "PolyfrostDebug", "Logcat exec unavailable on this device: ${e.message}")
                }
            } finally {
                _isCapturing.value = false
                runCatching { logcatProcess?.destroy() }
                logcatProcess = null
            }
        }
    }

    fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        runCatching { logcatProcess?.destroy() }
        logcatProcess = null
        _isCapturing.value = false
    }

    fun appendInternal(level: LogLevel, tag: String, message: String) {
        val ts = LINE_STAMP_FMT.format(Instant.now())
        val pid = Process.myPid()
        val tid = Thread.currentThread().id
        val line = "$ts $pid $tid ${level.code} $tag: $message"
        recordLine(line, explicitLevel = level)
    }

    private fun recordLine(rawLine: String, explicitLevel: LogLevel? = null) {
        val clean = sanitize(rawLine)
        val level = explicitLevel ?: LogLevel.fromLine(clean)
        val snapshot: List<LogEntry>
        synchronized(bufferLock) {
            if (ringBuffer.size >= MAX_LINES) {
                ringBuffer.removeFirst()
            }
            ringBuffer.addLast(LogEntry(id = nextId++, raw = clean, level = level))
            snapshot = ringBuffer.toList()
        }
        _entries.value = snapshot
        appendToLiveFile(clean)
    }

    private fun appendToLiveFile(line: String) {
        runCatching {
            if (!logsDir.exists()) logsDir.mkdirs()
            if (liveLogFile.exists() && liveLogFile.length() > MAX_FILE_BYTES) {
                if (oldLogFile.exists()) oldLogFile.delete()
                liveLogFile.renameTo(oldLogFile)
            }
            liveLogFile.appendText("$line\n")
            flushCounter++
            if (flushCounter % 40 == 0) {
                refreshSavedFiles()
            }
        }
    }

    fun clear() {
        synchronized(bufferLock) {
            ringBuffer.clear()
        }
        _entries.value = emptyList()
        runCatching {
            if (liveLogFile.exists()) liveLogFile.writeText("")
        }
        refreshSavedFiles()
        appendInternal(LogLevel.INFO, "PolyfrostDebug", "Runtime log buffer cleared.")
    }

    suspend fun saveSnapshot(summaryHeader: String = ""): Result<SavedLogFile> = withContext(Dispatchers.IO) {
        runCatching {
            if (!logsDir.exists()) logsDir.mkdirs()
            val fileName = "polyfrost_${FILE_STAMP_FMT.format(Instant.now())}.log"
            val target = File(logsDir, fileName)
            val content = buildExportText(summaryHeader, _entries.value)
            target.writeText(content)
            refreshSavedFiles()
            SavedLogFile(
                name = target.name,
                absolutePath = target.absolutePath,
                sizeBytes = target.length(),
                lastModifiedMs = target.lastModified(),
            )
        }
    }

    fun deleteSavedFiles() {
        runCatching {
            logsDir.listFiles()?.forEach { file ->
                if (file.name != liveLogFile.name) {
                    file.delete()
                }
            }
        }
        refreshSavedFiles()
    }

    fun readSavedFile(path: String): String? = runCatching {
        val f = File(path)
        if (f.exists() && f.canonicalPath.startsWith(logsDir.canonicalPath)) f.readText() else null
    }.getOrNull()

    fun refreshSavedFiles() {
        val files = logsDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                SavedLogFile(
                    name = it.name,
                    absolutePath = it.absolutePath,
                    sizeBytes = it.length(),
                    lastModifiedMs = it.lastModified(),
                )
            }
            .orEmpty()
        _savedFiles.value = files
    }

    fun buildExportText(summaryHeader: String, lines: List<LogEntry>): String = buildString {
        appendLine("=== Polyfrost Support Runtime Log ===")
        appendLine("Timestamp: ${Instant.now()}")
        appendLine("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
        appendLine("ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"} | PID: ${Process.myPid()}")
        if (summaryHeader.isNotBlank()) {
            appendLine(summaryHeader.trim())
        }
        appendLine("Lines: ${lines.size}")
        appendLine("=====================================")
        appendLine()
        for (entry in lines) {
            appendLine(entry.raw)
        }
    }

    /**
     * Uploads runtime logs to Pastes.dev using the official lucko/paste API:
     * POST https://api.pastes.dev/post
     * Content-Type: text/plain; charset=utf-8
     * User-Agent: required unique app identifier with contact/project URL.
     */
    suspend fun uploadToPastesDev(
        summaryHeader: String,
        overrideText: String? = null,
    ): PasteUploadResult = withContext(Dispatchers.IO) {
        val rawBody = sanitize(overrideText ?: buildExportText(summaryHeader, _entries.value))
        if (rawBody.isBlank()) {
            return@withContext PasteUploadResult.Err("No logs available to upload.")
        }
        val safeBody = if (rawBody.length > MAX_PASTE_CHARS) {
            "... (truncated earlier lines to fit Pastes.dev limit) ...\n" + rawBody.takeLast(MAX_PASTE_CHARS)
        } else {
            rawBody
        }
        try {
            val request = Request.Builder()
                .url(PASTES_DEV_POST_URL)
                .header(
                    "User-Agent",
                    "PolyfrostSupport-Android/${BuildConfig.VERSION_NAME} (dev.soul.support; https://github.com/Polyfrost)",
                )
                .post(safeBody.toRequestBody(TEXT_PLAIN_MEDIA_TYPE))
                .build()
            publicHttpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext PasteUploadResult.Err(
                        "Pastes.dev returned HTTP ${response.code}: ${bodyStr.take(160).ifBlank { response.message }}",
                    )
                }
                val key = parsePasteKey(bodyStr, response.header("Location"))
                if (key.isNullOrBlank()) {
                    return@withContext PasteUploadResult.Err("Upload succeeded but Pastes.dev returned no key.")
                }
                val url = "https://pastes.dev/$key"
                appendInternal(LogLevel.INFO, "PastesDev", "Uploaded logs -> $url")
                PasteUploadResult.Ok(key = key, url = url)
            }
        } catch (e: Exception) {
            val msg = e.message ?: e::class.java.simpleName
            appendInternal(LogLevel.ERROR, "PastesDev", "Upload failed: $msg")
            PasteUploadResult.Err("Failed to upload to Pastes.dev: $msg")
        }
    }

    companion object {
        const val PASTES_DEV_POST_URL = "https://api.pastes.dev/post"
        private const val MAX_LINES = 1500
        private const val MAX_FILE_BYTES = 2L * 1024L * 1024L
        private const val MAX_PASTE_CHARS = 900_000
        private val TEXT_PLAIN_MEDIA_TYPE = "text/plain; charset=utf-8".toMediaType()

        fun sanitize(input: String): String = input
            .replace(BEARER_REDACT_REGEX, "$1[REDACTED]")
            .replace(AUTH_HEADER_REDACT_REGEX, "$1[REDACTED]")

        fun parsePasteKey(jsonBody: String, locationHeader: String?): String? {
            runCatching {
                val obj = JSONObject(jsonBody)
                val key = obj.optString("key")
                if (key.isNotBlank() && key != "null") return key
            }
            if (!locationHeader.isNullOrBlank()) {
                val candidate = locationHeader.trim().trimEnd('/').substringAfterLast('/')
                if (candidate.isNotBlank()) return candidate
            }
            return null
        }
    }
}
