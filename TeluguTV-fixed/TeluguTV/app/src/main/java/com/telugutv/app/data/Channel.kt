package com.telugutv.app.data

/**
 * One playlist entry. Everything here comes from the M3U file – nothing is hardcoded.
 */
data class Channel(
    val id: String,
    /** Display name with trailing "(720p) [Not 24/7]" style tags removed. */
    val name: String,
    /** Name exactly as it appears in the playlist. */
    val rawName: String,
    val url: String,
    val logo: String?,
    val categories: List<String>,
    val tvgId: String?,
    val userAgent: String?,
    val referrer: String?,
    /** Trailing tags from the name, e.g. "720p • Not 24/7". */
    val tags: String,
) {
    val category: String
        get() = categories.take(2).joinToString(", ").ifEmpty { "Other" }

    val subtitle: String
        get() = if (tags.isBlank()) category else "$category • $tags"

    val initials: String
        get() = name.split(' ', '-', '_')
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifEmpty { "?" }
}
