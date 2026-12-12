package com.telugutv.app.ui.components

import android.view.KeyEvent as AKeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.telugutv.app.data.Channel
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.Surface1
import com.telugutv.app.ui.theme.Surface2
import com.telugutv.app.ui.theme.TextSecondary

/** Focusable pill button with a clearly visible focus state (white fill). */
@Composable
fun TvButton(
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: ImageVector? = null,
    selected: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val bg by animateColorAsState(
        targetValue = when {
            focused -> Color.White
            selected -> Surface2
            else -> Color(0xFF1F1F22)
        },
        label = "btnBg",
    )
    val fg = if (focused) Color.Black else Color.White

    Row(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(shape)
            .background(bg, shape)
            .then(if (selected && !focused) Modifier.border(2.dp, Accent, shape) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
            }
            .clickable(onClick = onClick)
            .padding(horizontal = if (text != null) 16.dp else 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = text, tint = fg, modifier = Modifier.size(22.dp))
            if (text != null) Spacer(Modifier.width(8.dp))
        }
        if (text != null) {
            Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Logo (cached by Coil) or a coloured placeholder built from the channel name. */
@Composable
fun ChannelArt(channel: Channel, modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    Box(
        modifier.background(placeholderBrush(channel.name)),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logo != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context).data(channel.logo).crossfade(true).build(),
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(if (compact) 3.dp else 14.dp),
                loading = { Placeholder(channel, compact) },
                error = { Placeholder(channel, compact) },
            )
        } else {
            Placeholder(channel, compact)
        }
    }
}

@Composable
private fun Placeholder(channel: Channel, compact: Boolean) {
    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
        if (compact) {
            Text(channel.initials, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        } else {
            Text(
                channel.name,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun placeholderBrush(name: String): Brush {
    val hue = ((name.hashCode() and 0x7fffffff) % 360).toFloat()
    val c1 = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.38f)))
    val c2 = Color(android.graphics.Color.HSVToColor(floatArrayOf((hue + 40f) % 360f, 0.65f, 0.20f)))
    return Brush.linearGradient(listOf(c1, c2))
}

/**
 * Netflix-style card. OK = play, long-press OK (or Menu) = toggle favourite.
 * Grows slightly and gets a white border when focused.
 */
@Composable
fun ChannelCard(
    channel: Channel,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var longHandled by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "cardScale")
    val shape = RoundedCornerShape(10.dp)

    Column(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Surface1)
            .then(if (focused) Modifier.border(3.dp, Color.White, shape) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
            }
            .onPreviewKeyEvent { ev ->
                when (ev.nativeKeyEvent.keyCode) {
                    AKeyEvent.KEYCODE_DPAD_CENTER,
                    AKeyEvent.KEYCODE_ENTER,
                    AKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        val n = ev.nativeKeyEvent
                        when (ev.type) {
                            KeyEventType.KeyDown -> {
                                if (n.repeatCount == 0) {
                                    pressed = true
                                    longHandled = false
                                } else if (pressed && !longHandled && n.eventTime - n.downTime >= 650) {
                                    longHandled = true
                                    onToggleFavourite()
                                }
                            }
                            KeyEventType.KeyUp -> {
                                if (pressed && !longHandled) onClick()
                                pressed = false
                                longHandled = false
                            }
                            else -> Unit
                        }
                        true
                    }
                    AKeyEvent.KEYCODE_MENU -> {
                        if (ev.type == KeyEventType.KeyDown) onToggleFavourite()
                        true
                    }
                    else -> false
                }
            }
            .clickable { onClick() },
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            ChannelArt(channel, Modifier.fillMaxSize())
            if (isFavourite) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "Favourite",
                    tint = Accent,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                channel.name,
                color = if (focused) Color.White else Color(0xFFE5E5E5),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                channel.subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Vertical grid of channel cards (used by Favourites / Movies / All / Search). */
@Composable
fun ChannelGrid(
    channels: List<Channel>,
    favourites: Set<String>,
    onPlay: (Channel) -> Unit,
    onToggleFavourite: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(190.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(channels, key = { it.id }) { ch ->
            ChannelCard(
                channel = ch,
                isFavourite = ch.id in favourites,
                onClick = { onPlay(ch) },
                onToggleFavourite = { onToggleFavourite(ch) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
