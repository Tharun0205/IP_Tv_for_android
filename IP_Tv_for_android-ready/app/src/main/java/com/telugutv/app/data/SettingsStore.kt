package com.telugutv.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.telugutv.app.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "telugutv_settings")

/** Favourites, playlist URL and playback settings – stored locally with DataStore. */
class SettingsStore(private val context: Context) {

    private object Keys {
        val URL = stringPreferencesKey("playlist_url_v2")
        val FAVOURITES = stringSetPreferencesKey("favourites")
        val BUFFER_MODE = intPreferencesKey("buffer_mode")
    }

    val playlistUrl: Flow<String> =
        context.dataStore.data.map { it[Keys.URL] ?: Constants.DEFAULT_PLAYLIST_URL }

    val favourites: Flow<Set<String>> =
        context.dataStore.data.map { it[Keys.FAVOURITES] ?: emptySet() }

    /** 0 = fast start, 1 = balanced, 2 = stable (slow internet). */
    val bufferMode: Flow<Int> =
        context.dataStore.data.map { it[Keys.BUFFER_MODE] ?: 1 }

    suspend fun setPlaylistUrl(url: String) {
        context.dataStore.edit { it[Keys.URL] = url }
    }

    suspend fun setBufferMode(mode: Int) {
        context.dataStore.edit { it[Keys.BUFFER_MODE] = mode }
    }

    /** Returns true if the channel was added, false if it was removed. */
    suspend fun toggleFavourite(id: String): Boolean {
        var added = false
        context.dataStore.edit { prefs ->
            val next = (prefs[Keys.FAVOURITES] ?: emptySet()).toMutableSet()
            added = next.add(id)
            if (!added) next.remove(id)
            prefs[Keys.FAVOURITES] = next
        }
        return added
    }
}
