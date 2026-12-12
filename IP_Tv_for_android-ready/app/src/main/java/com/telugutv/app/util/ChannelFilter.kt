package com.telugutv.app.util

import com.telugutv.app.data.Channel

object ChannelFilter {
    /**
     * Instant search by (partial) channel name or category.
     * Every word typed must match; spaces are ignored so "starmaa" finds "Star Maa".
     */
    fun search(channels: List<Channel>, query: String): List<Channel> {
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return channels
        return channels
            .filter { ch ->
                val hay = (ch.rawName + " " + ch.categories.joinToString(" ")).lowercase()
                val compact = hay.replace(" ", "")
                tokens.all { hay.contains(it) || compact.contains(it) }
            }
            .sortedBy { if (it.name.lowercase().startsWith(tokens[0])) 0 else 1 }
    }
}
