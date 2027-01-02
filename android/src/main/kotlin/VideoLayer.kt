package app.bbmplay

import android.net.Uri
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.bbmplay.data.Net
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Muted video surface synced to OwnMusic's audio engine so Studio EQ, Bass boost,
 * crossfade, lyrics, and Android Auto MediaSession stay uninterrupted.
 */
@OptIn(UnstableApi::class)
@Composable
fun SyncedVideoLayer(
    videoUrl: String,
    headers: Map<String, String>,
    playing: Boolean,
    positionMs: () -> Long,
    modifier: Modifier = Modifier,
    onReady: (Boolean) -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    var lifecycleResumed by remember { mutableStateOf(true) }
    val latestReady by rememberUpdatedState(onReady)
    val latestError by rememberUpdatedState(onError)
    val latestPlaying by rememberUpdatedState(playing)
    val latestPos by rememberUpdatedState(positionMs)

    val player = remember(videoUrl, headers) {
        val httpFactory = OkHttpDataSource.Factory(Net.media)
            .setUserAgent(Net.BROWSER)
            .apply { if (headers.isNotEmpty()) setDefaultRequestProperties(headers) }
        val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory)
        ExoPlayer.Builder(context, mediaSourceFactory).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_OFF
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ false,
            )
            val item = MediaItem.Builder()
                .setUri(Uri.parse(videoUrl))
                .apply { if (".m3u8" in videoUrl) setMimeType(MimeTypes.APPLICATION_M3U8) }
                .build()
            setMediaItem(item)
            val start = latestPos().coerceAtLeast(0L)
            if (start > 0L) seekTo(start)
            prepare()
            playWhenReady = latestPlaying && lifecycleResumed
        }
    }

    DisposableEffect(player) {
        latestReady(false)
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() = latestReady(true)
            override fun onPlayerError(error: PlaybackException) {
                latestReady(false)
                latestError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        lifecycleResumed = true
        if (latestPlaying) player.playWhenReady = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        lifecycleResumed = false
        player.playWhenReady = false
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        lifecycleResumed = false
        player.playWhenReady = false
    }

    LaunchedEffect(player, playing, lifecycleResumed) {
        player.playWhenReady = playing && lifecycleResumed
        while (true) {
            if (lifecycleResumed) {
                val target = latestPos().coerceAtLeast(0L)
                val drift = abs(player.currentPosition - target)
                if (drift > 1200L && player.playbackState == Player.STATE_READY) {
                    player.seekTo(target)
                }
            }
            delay(600L)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).also { tv -> player.setVideoTextureView(tv) }
        },
        update = { tv ->
            player.setVideoTextureView(tv)
        },
    )
}
