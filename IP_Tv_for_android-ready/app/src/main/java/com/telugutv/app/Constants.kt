package com.telugutv.app

object Constants {
    /** One or more playlist URLs separated by spaces. All are loaded and merged. */
    const val DEFAULT_PLAYLIST_URL =
        "https://iptv-org.github.io/iptv/languages/tel.m3u https://iptv-org.github.io/iptv/languages/eng.m3u"

    /** Cached playlist is considered fresh for 12 hours; refresh is also available manually. */
    const val CACHE_TTL_MS = 12L * 60 * 60 * 1000

    const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
}
