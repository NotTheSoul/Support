package dev.soul.support.core.model

/**
 * Exact validation rules mirrored from plus-backend/src/api/support/staff/public_name.rs.
 */
object PublicNameValidator {
    const val MAX_CHARS = 32

    private val BLOCKED: Set<Char> = setOf(
        '@', '<', '>', '*', '~', '`', '|', '\\', '[', ']', '#',
    )

    private val INVISIBLE: Set<Char> = setOf(
        '\u00ad', '\u200b', '\u200c', '\u200d', '\u200e', '\u200f',
        '\u2028', '\u2029', '\u202a', '\u202b', '\u202c', '\u202d',
        '\u202e', '\u2060', '\u2066', '\u2067', '\u2068', '\u2069',
        '\ufeff',
    )

    sealed interface ValidationResult {
        data object Clear : ValidationResult
        data class Valid(val cleaned: String) : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun validate(raw: String?): ValidationResult {
        if (raw == null) return ValidationResult.Clear
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ValidationResult.Clear
        if (trimmed.codePointCount(0, trimmed.length) > MAX_CHARS) {
            return ValidationResult.Invalid("Public name must be at most $MAX_CHARS characters.")
        }
        if (trimmed.any { it.isISOControl() || it in INVISIBLE }) {
            return ValidationResult.Invalid("Public name cannot contain hidden or control characters.")
        }
        if (trimmed.any { it in BLOCKED }) {
            return ValidationResult.Invalid("Public name cannot contain formatting symbols (@ < > * ~ ` | \\ [ ] #).")
        }
        return ValidationResult.Valid(trimmed)
    }
}
