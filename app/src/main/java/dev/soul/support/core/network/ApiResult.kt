package dev.soul.support.core.network

import dev.soul.support.core.model.ErrorCopy
import org.json.JSONObject
import retrofit2.Response
import java.io.IOException

enum class ApiErrorKind {
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    DEPLOYMENT_MISSING,
    CONFLICT,
    GONE,
    PAYLOAD_TOO_LARGE,
    VALIDATION,
    CLAIM_LIMIT,
    RATE_LIMITED,
    SERVER_ERROR,
    NETWORK,
    MALFORMED,
    STALE_EPOCH,
    OTHER,
}

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Err(
        val status: Int,
        val kind: ApiErrorKind,
        val code: String?,
        val message: String,
        val retryAfterSeconds: Long? = null,
    ) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Ok -> ApiResult.Ok(transform(value))
    is ApiResult.Err -> this
}

object ApiErrorParser {
    fun fromHttpError(status: Int, bodyText: String?, retryAfterHeader: String? = null): ApiResult.Err {
        val parsed = runCatching {
            if (bodyText.isNullOrBlank()) null else JSONObject(bodyText)
        }.getOrNull()
        val code = parsed?.optString("error")?.takeIf { it.isNotBlank() && it != "null" }
        val serverMsg = parsed?.optString("message")?.takeIf { it.isNotBlank() && it != "null" }
            ?: bodyText?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("{") && !it.startsWith("<") }
        val retryAfter = parsed?.optLong("retry_after")?.takeIf { it > 0 }
            ?: retryAfterHeader?.toLongOrNull()?.takeIf { it > 0 }

        val kind = when {
            status == 401 -> ApiErrorKind.UNAUTHORIZED
            status == 403 -> ApiErrorKind.FORBIDDEN
            (status == 404 || status == 405) && code == null -> ApiErrorKind.DEPLOYMENT_MISSING
            status == 404 -> ApiErrorKind.NOT_FOUND
            status == 409 -> ApiErrorKind.CONFLICT
            status == 410 -> ApiErrorKind.GONE
            status == 413 -> ApiErrorKind.PAYLOAD_TOO_LARGE
            status == 422 -> ApiErrorKind.VALIDATION
            status == 429 && code == "claim_limit" -> ApiErrorKind.CLAIM_LIMIT
            status == 429 -> ApiErrorKind.RATE_LIMITED
            status in 500..599 -> ApiErrorKind.SERVER_ERROR
            else -> ApiErrorKind.OTHER
        }
        return ApiResult.Err(
            status = status,
            kind = kind,
            code = code,
            message = ErrorCopy.describe(status, code, serverMsg),
            retryAfterSeconds = retryAfter,
        )
    }

    fun fromException(t: Throwable): ApiResult.Err = when (t) {
        is IOException -> ApiResult.Err(
            status = 0,
            kind = ApiErrorKind.NETWORK,
            code = null,
            message = "Unable to reach the server. Check your connection and try again.",
        )
        else -> ApiResult.Err(
            status = 0,
            kind = ApiErrorKind.MALFORMED,
            code = null,
            message = "Received an unexpected response from the server.",
        )
    }
}

suspend fun <T> safeApiCall(call: suspend () -> Response<T>): ApiResult<T?> {
    return try {
        val resp = call()
        if (resp.isSuccessful) {
            ApiResult.Ok(resp.body())
        } else {
            val errBody = runCatching { resp.errorBody()?.string() }.getOrNull()
            ApiErrorParser.fromHttpError(
                status = resp.code(),
                bodyText = errBody,
                retryAfterHeader = resp.headers()["Retry-After"],
            )
        }
    } catch (t: kotlinx.coroutines.CancellationException) {
        throw t
    } catch (t: Throwable) {
        ApiErrorParser.fromException(t)
    }
}
