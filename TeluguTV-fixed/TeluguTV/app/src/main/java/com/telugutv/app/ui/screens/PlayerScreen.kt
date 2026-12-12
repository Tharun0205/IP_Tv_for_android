package com.telugutv.app.ui.screens

import android.view.KeyEvent as AKeyEvent
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.clickable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.telugutv.app.data.Channel
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.components.ChannelArt
import com.telugutv.app.ui.components.TvButton
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(vm: MainViewModel) {
    val controller = vm.playerController
    val channel = vm.currentChannel
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootFocus = remember { FocusRequester() }
    var bannerVisible by remember { mutableStateOf(true) }

    if (channel == null) {
        LaunchedEffect(Unit) { vm.onBack() }
        return
    }

    val ui = controller.ui
    val list = vm.activeList
    val index = list.indexOfFirst { it.id == channel.id }

    // Release the player when the app goes to the background / the screen is left,
    // and resume the same channel when we come back.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START ->
                    vm.currentChannel?.let { controller.play(it, vm.bufferMode) }
                Lifecycle.Event.ON_STOP -> controller.release()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    // Zapping: same ExoPlayer instance, just a new media source.
    LaunchedEffect(channel.id) {
        controller.play(channel, vm.bufferMode)
        bannerVisible = true
        delay(5000)
        bannerVisible = false
    }

    // Keep key focus on the video surface unless the overlay / error panel needs it.
    LaunchedEffect(vm.overlayOpen, ui.error) {
        if (!vm.overlayOpen && ui.error == null) {
            delay(50)
            runCatching { rootFocus.requestFocus() }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                val first = ev.nativeKeyEvent.repeatCount == 0
                when (code) {
                    // Dedicated channel keys always work.
                    AKeyEvent.KEYCODE_CHANNEL_UP,
                    AKeyEvent.KEYCODE_PAGE_UP,
                    AKeyEvent.KEYCODE_MEDIA_NEXT -> {
                        if (first) vm.switchChannel(+1)
                        true
                    }
                    AKeyEvent.KEYCODE_CHANNEL_DOWN,
                    AKeyEvent.KEYCODE_PAGE_DOWN,
                    AKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        if (first) vm.switchChannel(-1)
                        true
                    }
                    else -> {
                        // D-pad shortcuts only while watching (no overlay / error panel).
                        if (vm.overlayOpen || ui.error != null) {
                            false
                        } else when (code) {
                            AKeyEvent.KEYCODE_DPAD_UP -> {
                                if (first) vm.switchChannel(+1)
                                true
                            }
                            AKeyEvent.KEYCODE_DPAD_DOWN -> {
                                if (first) vm.switchChannel(-1)
                                true
                            }
                            AKeyEvent.KEYCODE_DPAD_LEFT,
                            AKeyEvent.KEYCODE_DPAD_CENTER,
                            AKeyEvent.KEYCODE_ENTER,
                            AKeyEvent.KEYCODE_NUMPAD_ENTER,
                            AKeyEvent.KEYCODE_MENU -> {
                                if (first) vm.overlayOpen = true
                                true
                            }
                            AKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (first) vm.toggleFavourite(channel)
                                true
                            }
                            AKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            AKeyEvent.KEYCODE_MEDIA_PLAY,
                            AKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                if (first) controller.togglePause()
                                true
                            }
                            else -> false
                        }
                    }
                }
            }
            .focusable(),
    ) {
        // ---- video ----
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            update = { view -> view.player = controller.player },
        )

        // ---- loading indicator ----
        if (ui.buffering && ui.error == null) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = Accent, strokeWidth = 4.dp, modifier = Modifier.size(52.dp))
                if (ui.note != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        ui.note,
                        color = Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .background(Color(0x99000000), RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // ---- channel banner ----
        AnimatedVisibility(
            visible = bannerVisible && !vm.overlayOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .padding(horizontal = 48.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelArt(channel, Modifier.size(width = 112.dp, height = 63.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.name,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        channel.subtitle + (if (index >= 0) "   •   ${index + 1} / ${list.size}" else ""),
                        color = Color(0xFFDDDDDD),
                        fontSize = 15.sp,
                        maxLines = 1,
                    )
                }
                if (channel.id in vm.favourites) {
                    Icon(Icons.Filled.Favorite, contentDescription = "Favourite", tint = Accent, modifier = Modifier.size(28.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = bannerVisible && !vm.overlayOpen && ui.error == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Text(
                "▲ ▼  Change channel      ◀ / OK  Channel list      ▶  Favourite      Back  Exit",
                color = Color(0xFFDDDDDD),
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(bottom = 22.dp)
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // ---- error panel ----
        if (ui.error != null) {
            ErrorPanel(
                message = ui.error,
                onRetry = { controller.retry(vm.bufferMode) },
                onNext = { vm.switchChannel(+1) },
                onList = { vm.overlayOpen = true },
                onBack = { vm.onBack() },
            )
        }

        // ---- channel list overlay ----
        AnimatedVisibility(
            visible = vm.overlayOpen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            ChannelOverlay(vm, list, channel)
        }
    }
}

@Composable
private fun ErrorPanel(
    message: String,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onList: () -> Unit,
    onBack: () -> Unit,
) {
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { retryFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xE6000000)).padding(horizontal = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Can't play this channel", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(message, color = TextSecondary, fontSize = 17.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(text = "Retry", focusRequester = retryFocus, onClick = onRetry)
            TvButton(text = "Next channel", onClick = onNext)
            TvButton(text = "Channel list", onClick = onList)
            TvButton(text = "Back", onClick = onBack)
        }
    }
}

@Composable
private fun ChannelOverlay(vm: MainViewModel, list: List<Channel>, current: Channel) {
    val favs = vm.favourites
    val currentFocus = remember { FocusRequester() }
    val currentIndex = list.indexOfFirst { it.id == current.id }
    val listState = remember(vm.scopeAll) {
        LazyListState(firstVisibleItemIndex = (currentIndex - 3).coerceAtLeast(0))
    }

    LaunchedEffect(vm.scopeAll) {
        delay(120)
        runCatching { currentFocus.requestFocus() }
    }

    Column(
        Modifier
            .width(380.dp)
            .fillMaxHeight()
            .background(Color(0xF2101012))
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Text("Channels", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("${list.size} in list  •  Back to close", color = TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        if (vm.launchedList.isNotEmpty() && vm.launchedList.size != vm.ui.channels.size) {
            TvButton(
                text = if (vm.scopeAll) "Showing: All channels" else "Showing: ${vm.launchedListName}",
                onClick = { vm.scopeAll = !vm.scopeAll },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            itemsIndexed(list, key = { _, c -> c.id }) { i, c ->
                OverlayItem(
                    channel = c,
                    number = i + 1,
                    isCurrent = c.id == current.id,
                    isFavourite = c.id in favs,
                    focusRequester = if (c.id == current.id) currentFocus else null,
                    onClick = { vm.selectChannel(c) },
                    onToggleFavourite = { vm.toggleFavourite(c) },
                )
            }
        }
    }
}

@Composable
private fun OverlayItem(
    channel: Channel,
    number: Int,
    isCurrent: Boolean,
    isFavourite: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .clip(shape)
                .background(
                    when {
                        focused -> Color.White
                        isCurrent -> Color(0xFF3A1A1D)
                        else -> Color.Transparent
                    },
                    shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$number",
                color = if (focused) Color.Black else TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.width(30.dp),
            )
            ChannelArt(channel, Modifier.size(width = 56.dp, height = 32.dp).clip(RoundedCornerShape(4.dp)), compact = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    channel.name,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (isCurrent) "Now playing" else channel.subtitle,
                    color = if (focused) Color(0xFF444444) else if (isCurrent) Accent else TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        TvButton(
            icon = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            onClick = onToggleFavourite,
        )
    }
}
