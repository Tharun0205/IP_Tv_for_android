package com.telugutv.app.data

import android.content.Context
import com.telugutv.app.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface LoadResult {
    data class Success(
        val channels: List<Channel>,
        val fromCache: Boolean,
        val message: String?,
        val updatedAt: Long,
    ) : LoadResult

    data class Failure(val message: String) : LoadResult
}

/**
 * Downloads the M3U playlist, caches it on disk and parses it.
 * If the network fails, the last cached copy is used.
 */
class PlaylistRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun cacheDir(): File = File(context.cacheDir, "playlists").apply { mkdirs() }

    private fun cacheFile(url: String): File = File(cacheDir(), sha1(url) + ".m3u")

    /**
     * [spec] is one or more playlist URLs separated by spaces/commas/new lines.
     * All of them are loaded and merged into one channel list.
     */
    suspend fun load(spec: String, force: Boolean): LoadResult {
        val urls = spec.split(Regex("[\\s,]+")).filter { it.isNotBlank() }.distinct()
        if (urls.isEmpty()) return LoadResult.Failure("Invalid playlist URL")
        if (urls.size == 1) return loadOne(urls[0], force)

        val results = coroutineScope { urls.map { u -> async { loadOne(u, force) } }.awaitAll() }
        val ok = results.filterIsInstance<LoadResult.Success>()
        if (ok.isEmpty()) {
            return results.filterIsInstance<LoadResult.Failure>().first()
        }
        val failed = results.size - ok.size
        val message = ok.firstNotNullOfOrNull { it.message }
            ?: if (failed > 0) "$failed playlist(s) could not be loaded." else null
        return LoadResult.Success(
            channels = mergeChannels(ok.flatMap { it.channels }),
            fromCache = ok.all { it.fromCache },
            message = message,
            updatedAt = ok.maxOf { it.updatedAt },
        )
    }

    /** Channels with the same name become one channel with backup streams. */
    private fun mergeChannels(all: List<Channel>): List<Channel> {
        val order = LinkedHashMap<String, MutableList<Channel>>()
        for (ch in all) {
            val key = ch.name.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
            order.getOrPut(key.ifEmpty { ch.id }) { ArrayList() }.add(ch)
        }
        return order.values.map { group ->
            val first = group[0]
            if (group.size == 1) {
                first
            } else {
                val seen = HashSet<String>().apply { add(first.url) }
                val backups = ArrayList<StreamSource>(first.backups)
                backups.forEach { seen.add(it.url) }
                for (other in group.drop(1)) {
                    for (src in other.sources) {
                        if (seen.add(src.url)) backups.add(src)
                    }
                }
                first.copy(
                    categories = group.flatMap { it.categories }.filter { it != "Other" }.distinct()
                        .ifEmpty { listOf("Other") },
                    logo = group.firstNotNullOfOrNull { it.logo },
                    backups = backups,
                )
            }
        }
    }

    private fun languageOf(url: String): String? {
        val code = Regex("/languages/([a-z]+)\\.m3u", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.get(1)?.lowercase() ?: return null
        return when (code) {
            "tel" -> "Telugu"
            "eng" -> "English"
            "hin" -> "Hindi"
            "tam" -> "Tamil"
            "kan" -> "Kannada"
            "mal" -> "Malayalam"
            else -> null
        }
    }

    private suspend fun loadOne(url: String, force: Boolean): LoadResult = withContext(Dispatchers.IO) {
        val file = cacheFile(url)
        val lang = languageOf(url)

        if (!force && file.exists() && System.currentTimeMillis() - file.lastModified() < Constants.CACHE_TTL_MS) {
            val cached = runCatching { M3uParser.parse(file.readText(), lang) }.getOrNull().orEmpty()
            if (cached.isNotEmpty()) {
                return@withContext LoadResult.Success(cached, true, null, file.lastModified())
            }
        }

        try {
            val text = download(url)
            val channels = M3uParser.parse(text, lang)
            if (channels.isEmpty()) throw IOException("The playlist has no playable http/https entries")
            file.writeText(text)
            LoadResult.Success(channels, false, null, System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = if (file.exists()) {
                runCatching { M3uParser.parse(file.readText(), lang) }.getOrNull().orEmpty()
            } else emptyList()
            if (cached.isNotEmpty()) {
                LoadResult.Success(
                    cached, true,
                    "Couldn't update (${friendly(e)}). Showing saved playlist.",
                    file.lastModified(),
                )
            } else {
                LoadResult.Failure(friendly(e))
            }
        }
    }

    fun clearCache() {
        cacheDir().listFiles()?.forEach { it.delete() }
    }

    private fun download(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TeluguTV/1.0 (Android TV)")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server returned HTTP ${response.code}")
            return response.body?.string() ?: throw IOException("Empty response")
        }
    }

    private fun friendly(e: Exception): String = when (e) {
        is UnknownHostException -> "No internet connection"
        is SocketTimeoutException -> "Connection timed out"
        is IllegalArgumentException -> "Invalid playlist URL"
        else -> e.message ?: "Unknown error"
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
