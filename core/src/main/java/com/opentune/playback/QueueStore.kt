package com.opentune.playback

import android.content.Context
import com.opentune.data.library.SongRef
import com.opentune.data.model.QueueTier
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The queue as it was, so the app reopens on the song you left off at,
 * paused at the same point, with each song's part of the queue (the list,
 * queued by hand, autoplay) and shuffle and repeat as they were. Written by
 * [PlaybackService].
 *
 * The queue itself is saved whole, once per change, and the position in a
 * small file of its own every few seconds: rewriting a long queue just
 * because the song moved on cost more the longer the list was. Since the
 * playing song's index moves with shuffle, [Saved.currentId] is what restore
 * looks for, and [Saved.index] is only a fallback.
 */
object QueueStore {
    @Serializable
    data class Saved(
        val songs: List<SongRef>,
        val index: Int,
        val positionMs: Long,
        val source: String? = null,
        /** Each song's [QueueTier], in [songs]' order; null when all are the list's. */
        val tiers: List<QueueTier>? = null,
        val shuffle: Boolean = false,
        val repeat: Int = 0,
        /** The song playing when this was saved. */
        val currentId: String? = null,
        /** When this was written, so an older position never lands over a newer queue. */
        val savedAt: Long = 0L,
    )

    /** The part of [Saved] that changes as the queue plays: kept in its own small file. */
    @Serializable
    private data class Position(
        val index: Int,
        val positionMs: Long,
        val currentId: String? = null,
        val savedAt: Long = 0L,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private var file: File? = null
    private var positionFile: File? = null

    fun init(context: Context) {
        file = File(context.filesDir, "queue.json")
        positionFile = File(context.filesDir, "queue-position.json")
    }

    fun load(): Saved? {
        val saved = file?.takeIf { it.exists() }?.let { f ->
            runCatching { json.decodeFromString(Saved.serializer(), f.readText()) }.getOrNull()
        }?.takeIf { it.songs.isNotEmpty() } ?: return null
        val position = positionFile?.takeIf { it.exists() }?.let { f ->
            runCatching { json.decodeFromString(Position.serializer(), f.readText()) }.getOrNull()
        }
        // A position written before the queue was last edited belongs to another queue.
        if (position == null || position.savedAt < saved.savedAt) return saved
        return saved.copy(index = position.index, positionMs = position.positionMs, currentId = position.currentId ?: saved.currentId)
    }

    /** The queue's structure, with where it was at the moment of the write. */
    fun save(saved: Saved) {
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, "queue.json.tmp")
            tmp.writeText(json.encodeToString(Saved.serializer(), saved.copy(savedAt = saved.savedAt.takeIf { it > 0 } ?: System.currentTimeMillis())))
            tmp.renameTo(f)
        }
    }

    /** Just where playback is, written often and cheaply. */
    fun savePosition(index: Int, positionMs: Long, currentId: String?) {
        val f = positionFile ?: return
        runCatching {
            val tmp = File(f.parentFile, "queue-position.json.tmp")
            tmp.writeText(json.encodeToString(Position.serializer(), Position(index, positionMs, currentId, System.currentTimeMillis())))
            tmp.renameTo(f)
        }
    }
}
