package com.example.glasslauncher.ui.shade

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.glasslauncher.services.BadgeListenerService
import com.example.glasslauncher.ui.common.Pressable
import com.example.glasslauncher.ui.glass.ControlGlass
import com.example.glasslauncher.ui.glass.glassCard

@Immutable
data class MediaNowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val artwork: ImageBitmap?,
)

/**
 * Observes active system MediaSessions using the already-granted NotificationListenerService
 * component — requires zero additional permissions and works on stock non-rooted Android.
 */
@Stable
class MediaControllerState(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(MediaSessionManager::class.java)
    private val listenerComponent = ComponentName(appContext, BadgeListenerService::class.java)

    var nowPlaying by mutableStateOf<MediaNowPlaying?>(null)
        private set

    private var activeController: MediaController? = null
    private var started = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishFrom(activeController)
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishFrom(activeController)
        override fun onSessionDestroyed() {
            detachController()
            refresh()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        bindBest(list.orEmpty())
    }

    fun start() {
        if (started) return
        started = true
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            bindBest(manager.getActiveSessions(listenerComponent))
        }.onFailure {
            nowPlaying = null
        }
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        detachController()
    }

    fun refresh() {
        runCatching { bindBest(manager.getActiveSessions(listenerComponent)) }
            .onFailure { nowPlaying = null }
    }

    fun playPause() {
        val c = activeController ?: return
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() {
        activeController?.transportControls?.skipToNext()
    }

    fun previous() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun openPlayer() {
        val c = activeController ?: return
        val pi = c.sessionActivity
        if (pi != null) {
            runCatching { pi.send() }
            return
        }
        val launch = appContext.packageManager.getLaunchIntentForPackage(c.packageName) ?: return
        runCatching { appContext.startActivity(launch) }
    }

    private fun bindBest(controllers: List<MediaController>) {
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PAUSED || s == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull()

        if (best?.sessionToken == activeController?.sessionToken) {
            publishFrom(best)
            return
        }
        detachController()
        activeController = best
        best?.registerCallback(controllerCallback)
        publishFrom(best)
    }

    private fun detachController() {
        activeController?.let { runCatching { it.unregisterCallback(controllerCallback) } }
        activeController = null
    }

    private fun publishFrom(controller: MediaController?) {
        if (controller == null) {
            nowPlaying = null
            return
        }
        val meta = controller.metadata ?: run {
            nowPlaying = null
            return
        }
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: run {
                nowPlaying = null
                return
            }
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val artBmp = (
            meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            )?.asImageBitmap()
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        nowPlaying = MediaNowPlaying(
            packageName = controller.packageName,
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            artwork = artBmp,
        )
    }
}

@Composable
fun MediaPlayerCard(
    media: MediaNowPlaying,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(
                ControlGlass.copy(
                    cornerRadius = 20.dp,
                    tint = Color.Black.copy(alpha = 0.48f),
                ),
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Pressable(
            onClick = onOpen,
            pressedScale = 0.96f,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            val art = media.artwork
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = media.title,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                MusicNoteGlyph(Modifier.align(Alignment.Center))
            }
        }

        Pressable(
            onClick = onOpen,
            pressedScale = 0.98f,
            modifier = Modifier.weight(1f),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = media.title,
                    style = MediaTitleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (media.artist.isNotEmpty()) {
                    BasicText(
                        text = media.artist,
                        style = MediaArtistStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaButton(onClick = onPrevious, primary = false) { SkipGlyph(forward = false) }
            MediaButton(onClick = onPlayPause, primary = true) { PlayPauseGlyph(playing = media.isPlaying) }
            MediaButton(onClick = onNext, primary = false) { SkipGlyph(forward = true) }
        }
    }
}

@Composable
private fun MediaButton(
    onClick: () -> Unit,
    primary: Boolean,
    content: @Composable () -> Unit,
) {
    Pressable(
        onClick = onClick,
        pressedScale = 0.88f,
        modifier = Modifier
            .size(if (primary) 36.dp else 32.dp)
            .clip(CircleShape)
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.12f)),
    ) {
        Box(modifier = Modifier.align(Alignment.Center)) { content() }
    }
}

@Composable
private fun PlayPauseGlyph(playing: Boolean) {
    val tint = Color(0xFF141416)
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        if (playing) {
            val barW = w * 0.24f
            val barH = h * 0.72f
            val top = (h - barH) / 2f
            drawRoundRect(tint, Offset(w * 0.2f, top), Size(barW, barH), CornerRadius(2f, 2f))
            drawRoundRect(tint, Offset(w * 0.56f, top), Size(barW, barH), CornerRadius(2f, 2f))
        } else {
            val path = Path().apply {
                moveTo(w * 0.26f, h * 0.14f)
                lineTo(w * 0.84f, h * 0.5f)
                lineTo(w * 0.26f, h * 0.86f)
                close()
            }
            drawPath(path, tint, style = Fill)
        }
    }
}

@Composable
private fun SkipGlyph(forward: Boolean) {
    val tint = Color.White.copy(alpha = 0.9f)
    Canvas(Modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        if (forward) {
            val path = Path().apply {
                moveTo(w * 0.16f, h * 0.18f)
                lineTo(w * 0.68f, h * 0.5f)
                lineTo(w * 0.16f, h * 0.82f)
                close()
            }
            drawPath(path, tint, style = Fill)
            drawRoundRect(tint, Offset(w * 0.74f, h * 0.2f), Size(w * 0.14f, h * 0.6f), CornerRadius(2f, 2f))
        } else {
            drawRoundRect(tint, Offset(w * 0.12f, h * 0.2f), Size(w * 0.14f, h * 0.6f), CornerRadius(2f, 2f))
            val path = Path().apply {
                moveTo(w * 0.84f, h * 0.18f)
                lineTo(w * 0.32f, h * 0.5f)
                lineTo(w * 0.84f, h * 0.82f)
                close()
            }
            drawPath(path, tint, style = Fill)
        }
    }
}

@Composable
private fun MusicNoteGlyph(modifier: Modifier = Modifier) {
    val tint = Color.White.copy(alpha = 0.65f)
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.34f, h * 0.76f))
        drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.72f, h * 0.68f))
        val stroke = 1.8.dp.toPx()
        drawLine(tint, Offset(w * 0.46f, h * 0.74f), Offset(w * 0.46f, h * 0.22f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.84f, h * 0.66f), Offset(w * 0.84f, h * 0.16f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.46f, h * 0.22f), Offset(w * 0.84f, h * 0.16f), stroke * 1.4f, StrokeCap.Round)
    }
}

private val MediaTitleStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
private val MediaArtistStyle = TextStyle(color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
