package com.opentune.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.opentune.MainActivity
import com.opentune.R
import com.opentune.data.library.LibraryStore
import com.opentune.data.model.Song
import com.opentune.data.model.artworkAt
import com.opentune.data.subsonic.Subsonic
import com.opentune.playback.toSong
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The home-screen widget: cover, title and artist, previous / play-pause /
 * next, a progress line, and the heart where there's room.
 *
 * The playback buttons are media-button events sent through Media3's
 * [MediaButtonReceiver], which starts the player service if it isn't
 * running (resuming the saved queue), the same path a Bluetooth headset's
 * buttons take. The heart goes straight to the library. The last song shown
 * is kept, cover included, so the widget isn't blank after a restart.
 */
@OptIn(UnstableApi::class)
open class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = load(context)
        render(context, state)
        // The cover may already be on disk from last time; loadCover takes it from
        // there rather than fetching it again (see there).
        if (state.thumbnailUrl != null && coverCache?.first != state.thumbnailUrl) {
            coverFor = state.thumbnailUrl
            loadCover(context, state)
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        render(context, load(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_LIKE) return
        val state = load(context)
        val id = state.videoId ?: return
        val song = Song(id, state.title, state.artist, state.thumbnailUrl)
        LibraryStore.setLiked(song, !LibraryStore.isLiked(id))
        val next = state.copy(liked = LibraryStore.isLiked(id))
        last = next
        render(context, next, transportOnly = true)
    }

    private data class State(
        val videoId: String? = null,
        val title: String = "",
        val artist: String = "",
        val thumbnailUrl: String? = null,
        val playing: Boolean = false,
        val liked: Boolean = false,
        /** Where the song is, for the progress line and the time that ticks with it. */
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
    )

    companion object {
        private const val ACTION_LIKE = "com.opentune.widget.LIKE"
        private const val PREFS = "widget"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var last: State? = null
        private var coverFor: String? = null
        private var coverJob: Job? = null
        /** The decoded cover, by thumbnail URL: a pause or a like doesn't read and decode it again. */
        private var coverCache: Pair<String, Bitmap>? = null

        /** What one widget family draws: their layouts differ, so what can be set on them does too. */
        private class Design(val provider: Class<*>, val layout: Int, val like: Boolean, val time: Boolean)

        private val designs = listOf(
            Design(NowPlayingWidget::class.java, R.layout.widget_now_playing, like = false, time = false),
            Design(AlbumArtWidget::class.java, R.layout.widget_album_art, like = true, time = true),
            Design(StudioWidget::class.java, R.layout.widget_studio, like = true, time = true),
        )

        /** Brings every placed widget up to date with [player]; cheap when nothing changed. */
        fun refresh(context: Context, player: Player?) {
            val item = player?.currentMediaItem
            val song = item?.toSong()
            val state = State(
                videoId = song?.videoId,
                title = song?.title.orEmpty(),
                artist = song?.artist.orEmpty(),
                thumbnailUrl = song?.thumbnailUrl,
                playing = player?.isPlaying == true,
                liked = song?.videoId?.let(LibraryStore::isLiked) == true,
                positionMs = player?.currentPosition?.coerceAtLeast(0) ?: 0L,
                durationMs = player?.duration?.takeIf { it > 0 } ?: 0L,
            )
            val before = last
            if (state == before) return
            last = state
            save(context, state)
            // Only the transport, the heart or the position moved: update those views
            // rather than sending the whole widget, cover included, through the binder.
            val transportOnly = before != null && before.videoId == state.videoId &&
                before.title == state.title && before.artist == state.artist && before.thumbnailUrl == state.thumbnailUrl
            render(context, state, transportOnly)
            if (state.thumbnailUrl != before?.thumbnailUrl) {
                coverFor = state.thumbnailUrl
                loadCover(context.applicationContext, state)
            }
        }

        /** The player has gone: keep the song shown, with Play rather than Pause. */
        fun stopped(context: Context) {
            val state = (last ?: load(context)).copy(playing = false)
            last = state
            render(context, state, transportOnly = true)
        }

        private fun loadCover(context: Context, state: State) {
            coverJob?.cancel()
            val file = coverFile(context)
            val thumb = state.thumbnailUrl ?: return
            val url = Subsonic.resolveCover(thumb.artworkAt(COVER_PX))
            if (url == null) {
                file.delete()
                coverCache = null
                render(context, state)
                return
            }
            coverJob = scope.launch {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                // What's already on disk for this song is read, not fetched again.
                val kept = prefs.getString("cover-thumbnail", null) == thumb && file.exists()
                val bitmap = withContext(Dispatchers.IO) {
                    (if (kept) BitmapFactory.decodeFile(file.path) else null) ?: fetchCover(context, url, file)?.also {
                        prefs.edit { putString("cover-thumbnail", thumb) }
                    }
                }
                if (bitmap == null || coverFor != thumb) return@launch
                coverCache = thumb to bitmap
                render(context, last ?: state)
            }
        }

        /** Fetches [url] and writes it to [file]; the bitmap it read, or null. Runs off the main thread. */
        private suspend fun fetchCover(context: Context, url: String, file: File): Bitmap? {
            val request = ImageRequest.Builder(context).data(url).size(COVER_PX).allowHardware(false).build()
            val bitmap = (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return null
            val temporary = File.createTempFile("widget-cover-", ".jpg", context.cacheDir)
            return try {
                val written = runCatching { temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) } }.getOrDefault(false)
                if (written && temporary.renameTo(file)) bitmap else null
            } finally {
                temporary.delete()
            }
        }

        private fun render(context: Context, state: State, transportOnly: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context)
            // Nothing placed: nothing drawn, and no cover decoded for it.
            val placed = designs.mapNotNull { design ->
                val ids = manager.getAppWidgetIds(ComponentName(context, design.provider))
                if (ids.isEmpty()) null else design to ids
            }
            if (placed.isEmpty()) return
            val cover = coverCache?.takeIf { it.first == state.thumbnailUrl }?.second
            for ((design, ids) in placed) {
                for (id in ids) {
                    val views = RemoteViews(context.packageName, design.layout)
                    if (transportOnly) {
                        transport(context, views, state, design)
                        manager.partiallyUpdateAppWidget(id, views)
                        continue
                    }
                    val empty = state.videoId == null
                    views.setTextViewText(R.id.widget_title, if (empty) context.getString(R.string.widget_nothing_playing) else state.title)
                    views.setTextViewText(R.id.widget_artist, if (empty) context.getString(R.string.widget_open) else state.artist)
                    if (cover != null) views.setImageViewBitmap(R.id.widget_cover, cover) else views.setImageViewResource(R.id.widget_cover, R.drawable.ic_widget_cover)
                    views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ))
                    views.setOnClickPendingIntent(R.id.widget_previous, mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
                    views.setOnClickPendingIntent(R.id.widget_next, mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT))
                    if (design.like) views.setOnClickPendingIntent(R.id.widget_like, likeIntent(context))
                    transport(context, views, state, design)
                    manager.updateAppWidget(id, views)
                }
            }
        }

        /**
         * The parts that change as the song plays: play/pause, the heart, the
         * progress line and the time. Everything else stays as it was when this
         * is sent as a partial update.
         */
        private fun transport(context: Context, views: RemoteViews, state: State, design: Design) {
            views.setImageViewResource(R.id.widget_play, if (state.playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
            views.setContentDescription(R.id.widget_play, context.getString(if (state.playing) R.string.widget_pause else R.string.widget_play))
            views.setOnClickPendingIntent(R.id.widget_play, mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            if (design.like) {
                views.setImageViewResource(R.id.widget_like, if (state.liked) R.drawable.ic_widget_heart_filled else R.drawable.ic_widget_heart)
                views.setContentDescription(R.id.widget_like, context.getString(if (state.liked) R.string.widget_unlike else R.string.widget_like))
            }
            val known = state.durationMs > 0
            val progress = if (known) ((state.positionMs * PROGRESS_MAX) / state.durationMs).toInt().coerceIn(0, PROGRESS_MAX.toInt()) else 0
            views.setProgressBar(R.id.widget_progress, PROGRESS_MAX.toInt(), progress, !known)
            if (design.time) {
                // Ticks in the launcher on its own; the app only has to say when and whether.
                views.setChronometer(R.id.widget_time, SystemClock.elapsedRealtime() - state.positionMs, null, state.playing && known)
                views.setTextViewText(R.id.widget_total, time(state.durationMs))
            }
        }

        private fun time(ms: Long): String {
            val total = (ms / 1000).coerceAtLeast(0)
            val h = total / 3_600
            val m = total % 3_600 / 60
            val s = total % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

        private fun mediaKey(context: Context, keyCode: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setComponent(ComponentName(context, MediaButtonReceiver::class.java))
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            return PendingIntent.getBroadcast(context, keyCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        private fun likeIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 1, Intent(context, NowPlayingWidget::class.java).setAction(ACTION_LIKE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun coverFile(context: Context) = File(context.cacheDir, "widget-cover.jpg")

        private fun save(context: Context, s: State) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString("id", s.videoId)
            putString("title", s.title)
            putString("artist", s.artist)
            putString("thumb", s.thumbnailUrl)
            putBoolean("liked", s.liked)
            putBoolean("playing", s.playing)
            putLong("position", s.positionMs)
            putLong("duration", s.durationMs)
        }

        private fun load(context: Context): State {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val id = p.getString("id", null)
            return State(
                id, p.getString("title", "").orEmpty(), p.getString("artist", "").orEmpty(), p.getString("thumb", null),
                playing = last?.playing ?: p.getBoolean("playing", false),
                liked = id?.let(LibraryStore::isLiked) == true,
                positionMs = p.getLong("position", 0),
                durationMs = p.getLong("duration", 0),
            )
        }

        private const val COVER_PX = 384
        private const val PROGRESS_MAX = 1_000L
    }
}

/** Artwork-first and spacious transport variants, sharing playback and durable state. */
class AlbumArtWidget : NowPlayingWidget()
class StudioWidget : NowPlayingWidget()
