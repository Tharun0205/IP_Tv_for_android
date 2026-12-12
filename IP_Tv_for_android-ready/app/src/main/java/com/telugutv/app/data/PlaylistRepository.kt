package com.telugutv.app.data

import android.content.Context
import com.telugutv.app.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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

    suspend fun load(url: String, force: Boolean): LoadResult = withContext(Dispatchers.IO) {
        val file = cacheFile(url)

        if (!force && file.exists() && System.currentTimeMillis() - file.lastModified() < Constants.CACHE_TTL_MS) {
            val cached = runCatching { M3uParser.parse(file.readText()) }.getOrNull().orEmpty()
            if (cached.isNotEmpty()) {
                return@withContext LoadResult.Success(cached, true, null, file.lastModified())
            }
        }

        try {
            val text = download(url)
            val channels = M3uParser.parse(text)
            if (channels.isEmpty()) throw IOException("The playlist has no playable http/https entries")
            file.writeText(text)
            LoadResult.Success(channels, false, null, System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = if (file.exists()) {
                runCatching { M3uParser.parse(file.readText()) }.getOrNull().orEmpty()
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
