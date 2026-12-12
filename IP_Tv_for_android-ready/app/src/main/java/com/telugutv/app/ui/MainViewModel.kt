package com.telugutv.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import com.telugutv.app.Constants
import com.telugutv.app.data.Channel
import com.telugutv.app.data.LoadResult
import com.telugutv.app.data.PlaylistRepository
import com.telugutv.app.data.SettingsStore
import com.telugutv.app.player.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, SEARCH, SETTINGS, PLAYER }

data class UiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val channels: List<Channel> = emptyList(),
    val error: String? = null,
    val fromCache: Boolean = false,
    val updatedAt: Long? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = SettingsStore(app)
    private val repo = PlaylistRepository(app)
    val playerController = PlayerController(app)

    // ---- state observed by Compose ----
    var ui by mutableStateOf(UiState())
        private set
    var favourites by mutableStateOf<Set<String>>(emptySet())
        private set
    var bufferMode by mutableIntStateOf(1)
        private set
    var playlistUrl by mutableStateOf(Constants.DEFAULT_PLAYLIST_URL)
        private set

    var screen by mutableStateOf(Screen.HOME)
        private set
    var homeTab by mutableIntStateOf(0)

    // ---- playback / channel zapping ----
    var currentChannel by mutableStateOf<Channel?>(null)
        private set
    var overlayOpen by mutableStateOf(false)
    var launchedList by mutableStateOf<List<Channel>>(emptyList())
        private set
    var launchedListName by mutableStateOf("")
        private set
    var scopeAll by mutableStateOf(false)

    private val backStack = ArrayDeque<Screen>()
    private var loadJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    /** The list that previous/next channel and the channel overlay operate on. */
    val activeList: List<Channel>
        get() = if (scopeAll || launchedList.isEmpty()) ui.channels else launchedList

    init {
        viewModelScope.launch { settings.favourites.collect { favourites = it } }
        viewModelScope.launch { settings.bufferMode.collect { bufferMode = it } }
        viewModelScope.launch {
            playlistUrl = settings.playlistUrl.first()
            loadPlaylist(force = false)
        }
    }

    // ------------------------------------------------------------------ playlist

    fun loadPlaylist(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            ui = ui.copy(loading = ui.channels.isEmpty(), refreshing = true, error = null)
            when (val r = repo.load(playlistUrl, force)) {
                is LoadResult.Success -> {
                    ui = UiState(
                        loading = false,
                        refreshing = false,
                        channels = r.channels,
                        error = null,
                        fromCache = r.fromCache,
                        updatedAt = r.updatedAt,
                    )
                    when {
                        r.message != null -> toast(r.message)
                        force -> toast("Playlist updated: ${r.channels.size} channels")
                    }
                }
                is LoadResult.Failure -> {
                    ui = ui.copy(
                        loading = false,
                        refreshing = false,
                        error = if (ui.channels.isEmpty()) r.message else null,
                    )
                    toast("Playlist error: ${r.message}")
                }
            }
        }
    }

    fun updatePlaylistUrl(raw: String) {
        val url = raw.trim()
        if (!(url.startsWith("http://", true) || url.startsWith("https://", true))) {
            toast("Enter a full http:// or https:// playlist URL")
            return
        }
        viewModelScope.launch {
            settings.setPlaylistUrl(url)
            playlistUrl = url
            ui = UiState(loading = true)
            loadPlaylist(force = true)
        }
    }

    fun resetPlaylistUrl() = updatePlaylistUrl(Constants.DEFAULT_PLAYLIST_URL)

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.clearCache()
                val loader = getApplication<Application>().imageLoader
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            toast("Cache cleared")
        }
    }

    fun updateBufferMode(mode: Int) {
        viewModelScope.launch { settings.setBufferMode(mode) }
    }

    // ------------------------------------------------------------------ favourites

    fun toggleFavourite(channel: Channel) {
        viewModelScope.launch {
            val added = settings.toggleFavourite(channel.id)
            toast(if (added) "Added to favourites: ${channel.name}" else "Removed from favourites: ${channel.name}")
        }
    }

    // ------------------------------------------------------------------ navigation

    fun navigate(to: Screen) {
        if (to == screen) return
        backStack.addLast(screen)
        screen = to
    }

    fun onBack() {
        if (screen == Screen.PLAYER && overlayOpen) {
            overlayOpen = false
            return
        }
        overlayOpen = false
        val previous = backStack.removeLastOrNull()
        if (previous != null) screen = previous
    }

    // ------------------------------------------------------------------ channel zapping

    fun playChannel(channel: Channel, list: List<Channel>, listName: String) {
        launchedList = list
        launchedListName = listName
        scopeAll = false
        currentChannel = channel
        overlayOpen = false
        navigate(Screen.PLAYER)
    }

    fun switchChannel(offset: Int) {
        val list = activeList
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == currentChannel?.id }
        val next = if (idx < 0) 0 else Math.floorMod(idx + offset, list.size)
        currentChannel = list[next]
    }

    fun selectChannel(channel: Channel) {
        currentChannel = channel
        overlayOpen = false
    }

    private fun toast(message: String) {
        _events.tryEmit(message)
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }
}
