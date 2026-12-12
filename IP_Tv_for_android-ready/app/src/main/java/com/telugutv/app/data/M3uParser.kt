package com.telugutv.app.data

/**
 * Parser for extended M3U playlists (#EXTM3U / #EXTINF).
 *
 * Reads: tvg-id, tvg-logo, group-title (";"-separated categories supported),
 * #EXTGRP, #EXTVLCOPT http-user-agent / http-referrer.
 * Entries that need a DRM licence (#KODIPROP ... license) are skipped because
 * this app never attempts to bypass DRM. Only http/https stream URLs are kept.
 */
object M3uParser {

    private val ATTR = Regex("""([A-Za-z0-9_\-]+)="([^"]*)"""")
    private val TRAILING_TAG = Regex("""\s*[(\[]([^)\]]*)[)\]]\s*$""")
    private val SPACES = Regex("\\s+")

    fun parse(text: String, language: String? = null): List<Channel> {
        val out = ArrayList<Channel>()
        val usedIds = HashSet<String>()

        var header: String? = null
        var userAgent: String? = null
        var referrer: String? = null
        var extGroup: String? = null
        var needsLicence = false

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                header = line
                userAgent = null
                referrer = null
                extGroup = null
                needsLicence = false
            } else if (line.startsWith("#EXTVLCOPT:", ignoreCase = true)) {
                val kv = line.substringAfter(':')
                val key = kv.substringBefore('=').trim().lowercase()
                val value = kv.substringAfter('=', "").trim().trim('"')
                if (value.isNotEmpty()) {
                    when (key) {
                        "http-user-agent" -> userAgent = value
                        "http-referrer", "http-referer" -> referrer = value
                    }
                }
            } else if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                extGroup = line.substringAfter(':').trim()
            } else if (line.startsWith("#KODIPROP:", ignoreCase = true)) {
                if (line.contains("license", ignoreCase = true)) needsLicence = true
            } else if (line.startsWith("#")) {
                // other directives / comments – ignore
            } else {
                val h = header
                val isHttp = line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true)
                if (h != null && isHttp && !needsLicence) {
                    val channel = buildChannel(h, line, userAgent, referrer, extGroup, usedIds, language)
                    if (channel != null) out.add(channel)
                }
                header = null
                userAgent = null
                referrer = null
                extGroup = null
                needsLicence = false
            }
        }
        return out
    }

    private fun buildChannel(
        header: String,
        url: String,
        userAgent: String?,
        referrer: String?,
        extGroup: String?,
        used: MutableSet<String>,
        language: String?,
    ): Channel? {
        val lastQuote = header.lastIndexOf('"')
        val comma = header.indexOf(',', if (lastQuote >= 0) lastQuote else 0)
        val title = if (comma >= 0) header.substring(comma + 1).trim() else ""
        val attrPart = if (comma >= 0) header.substring(0, comma) else header
        val attrs = ATTR.findAll(attrPart).associate { it.groupValues[1].lowercase() to it.groupValues[2] }

        val rawName = title.ifBlank { attrs["tvg-name"].orEmpty() }.trim()
        if (rawName.isEmpty()) return null

        // Strip trailing "(720p)" / "[Not 24/7]" tags from the display name.
        var base = rawName
        val tags = ArrayList<String>()
        while (true) {
            val m = TRAILING_TAG.find(base) ?: break
            val tag = m.groupValues[1].trim()
            if (tag.isNotEmpty()) tags.add(0, tag)
            base = base.removeRange(m.range).trimEnd()
        }
        val name = base.replace(SPACES, " ").trim().ifEmpty { rawName }

        val groupRaw = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: extGroup.orEmpty()
        val categories = groupRaw.split(';', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { if (it.equals("Undefined", ignoreCase = true)) "Other" else it }
            .distinct()
            .ifEmpty { listOf("Other") }

        val tvgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
        val logo = attrs["tvg-logo"]?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }

        // Stable id (survives URL changes); suffix added only for exact duplicates.
        val baseId = (tvgId ?: "") + "|" + rawName.lowercase()
        var id = baseId
        var n = 2
        while (!used.add(id)) {
            id = "$baseId#$n"
            n++
        }

        return Channel(
            id = id,
            name = name,
            rawName = rawName,
            url = url,
            logo = logo,
            categories = categories,
            tvgId = tvgId,
            userAgent = userAgent,
            referrer = referrer,
            tags = tags.joinToString(" • "),
            language = language,
        )
    }
}
