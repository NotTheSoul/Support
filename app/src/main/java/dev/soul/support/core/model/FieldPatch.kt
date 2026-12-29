package dev.soul.support.core.model

/**
 * Explicit three-way representation for Rust serde_with::rust::double_option fields:
 * - [Omitted]: do not include key in JSON object
 * - [Clear]: serialize key with explicit JSON null
 * - [Set]: serialize key with non-null value
 */
sealed interface FieldPatch<out T> {
    data object Omitted : FieldPatch<Nothing>
    data object Clear : FieldPatch<Nothing>
    data class Set<T>(val value: T) : FieldPatch<T>

    val isPresent: Boolean get() = this !is Omitted
}

fun <T> FieldPatch<T>.applyToMap(map: MutableMap<String, Any?>, key: String) {
    when (this) {
        FieldPatch.Omitted -> Unit
        FieldPatch.Clear -> map[key] = null
        is FieldPatch.Set -> map[key] = value
    }
}
