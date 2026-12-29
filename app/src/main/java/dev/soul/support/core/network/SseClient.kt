package dev.soul.support.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.random.Random

data class SseEvent(
    val event: String,
    val data: String,
    val id: String? = null,
)

sealed interface SseStreamState {
    data object Connected : SseStreamState
    data class Event(val sse: SseEvent) : SseStreamState
    data class Reconnecting(val retryInSeconds: Int, val reason: String) : SseStreamState
    data class Unauthorized(val status: Int) : SseStreamState
    data class Unavailable(val message: String) : SseStreamState
}

/**
 * Pure parser exposed for unit testing of named events, multiline data fields, heartbeats, and malformed lines.
 */
object SseParser {
    fun parseLines(lines: Sequence<String>): Sequence<SseEvent> = sequence {
        var eventName = "message"
        val dataLines = mutableListOf<String>()
        var eventId: String? = null

        suspend fun SequenceScope<SseEvent>.flush() {
            if (dataLines.isNotEmpty()) {
                yield(
                    SseEvent(
                        event = eventName,
                        data = dataLines.joinToString("\n"),
                        id = eventId,
                    ),
                )
            }
            eventName = "message"
            dataLines.clear()
            eventId = null
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd('\r')
            if (line.isEmpty()) {
                flush()
                continue
            }
            if (line.startsWith(":")) {
                // Heartbeat / comment frame — ignore safely
                continue
            }
            val colonIdx = line.indexOf(':')
            val field = if (colonIdx >= 0) line.substring(0, colonIdx) else line
            val rawValue = if (colonIdx >= 0) line.substring(colonIdx + 1) else ""
            val value = if (rawValue.startsWith(" ")) rawValue.substring(1) else rawValue
            when (field) {
                "event" -> eventName = value.ifBlank { "message" }
                "data" -> dataLines += value
                "id" -> if (!value.contains('\u0000')) eventId = value
                else -> Unit // ignore unknown/retry fields gracefully
            }
        }
        flush()
    }
}

class SupportSseClient(
    private val sseClient: OkHttpClient,
    private val urlProvider: () -> String,
) {
    fun stream(): Flow<SseStreamState> = flow {
        var backoffMs = 2_000L
        while (true) {
            val request = Request.Builder()
                .url(urlProvider())
                .header("Accept", "text/event-stream")
                .header("Cache-Control", "no-cache")
                .build()

            try {
                sseClient.newCall(request).execute().use { response ->
                    when (response.code) {
                        401 -> {
                            emit(SseStreamState.Unauthorized(401))
                            return@flow
                        }
                        403 -> {
                            emit(SseStreamState.Unauthorized(403))
                            return@flow
                        }
                        404, 405 -> {
                            emit(SseStreamState.Unavailable("Live event stream is not available for this account or deployment."))
                            return@flow
                        }
                    }
                    if (!response.isSuccessful) {
                        val waitSec = ((backoffMs + Random.nextLong(0, 1000)) / 1000).toInt()
                        emit(SseStreamState.Reconnecting(waitSec, "Server returned ${response.code}"))
                        delay(backoffMs + Random.nextLong(0, 800))
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                        return@use
                    }

                    backoffMs = 2_000L
                    emit(SseStreamState.Connected)

                    val body = response.body ?: return@use
                    val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
                    val lineSeq = generateSequence { reader.readLine() }
                    for (evt in SseParser.parseLines(lineSeq)) {
                        emit(SseStreamState.Event(evt))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                val jitter = Random.nextLong(0, 1000)
                val waitSec = ((backoffMs + jitter) / 1000).toInt().coerceAtLeast(1)
                emit(SseStreamState.Reconnecting(waitSec, "Connection interrupted"))
                delay(backoffMs + jitter)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
        }
    }.flowOn(Dispatchers.IO)
}
