package com.opentune.playback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.opentune.data.library.SongRef
import com.opentune.data.model.QueueTier
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class QueueStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() {
        File(context.filesDir, "queue.json").delete()
        File(context.filesDir, "queue-position.json").delete()
        QueueStore.init(context)
    }

    private fun songs(count: Int) = (0 until count).map { SongRef("id$it", "Song $it", "Artist") }

    @Test fun aLongQueueKeepsItsPlacePastTwoHundred() {
        val tiers = MutableList(1_000) { QueueTier.CONTEXT }.apply { this[500] = QueueTier.USER }
        QueueStore.save(
            QueueStore.Saved(
                songs(1_000), index = 500, positionMs = 61_000,
                tiers = tiers, shuffle = true, repeat = 2, currentId = "id500",
            ),
        )
        val back = QueueStore.load()!!
        // A big playlist used to be cut to its first 200 songs, and the index clamped
        // into them: reopening from the middle landed near the start, on another song.
        assertEquals(1_000, back.songs.size)
        assertEquals(500, back.index)
        assertEquals("id500", back.currentId)
        assertEquals(QueueTier.USER, back.tiers!![500])
        assertTrue(back.shuffle)
        assertEquals(2, back.repeat)
    }

    @Test fun aNewerPositionWins() {
        QueueStore.save(QueueStore.Saved(songs(10), index = 1, positionMs = 1_000, savedAt = 100))
        QueueStore.savePosition(index = 7, positionMs = 9_000, currentId = "id7")
        val back = QueueStore.load()!!
        assertEquals(7, back.index)
        assertEquals(9_000, back.positionMs)
        assertEquals("id7", back.currentId)
    }

    @Test fun anOlderPositionDoesNotLandOverANewerQueue() {
        QueueStore.savePosition(index = 7, positionMs = 9_000, currentId = "id7")
        QueueStore.save(QueueStore.Saved(songs(10), index = 1, positionMs = 1_000, savedAt = System.currentTimeMillis() + 60_000))
        val back = QueueStore.load()!!
        assertEquals(1, back.index)
        assertEquals(1_000, back.positionMs)
    }

    @Test fun aQueueSavedByAnOlderVersionStillLoads() {
        // What the previous format wrote: no currentId, tiers, shuffle or savedAt.
        File(context.filesDir, "queue.json").writeText(
            """{"songs":[{"videoId":"a","title":"A","artist":"X"},{"videoId":"b","title":"B","artist":"Y"}],"index":1,"positionMs":4200}""",
        )
        val back = QueueStore.load()!!
        assertEquals(2, back.songs.size)
        assertEquals(1, back.index)
        assertEquals(4_200, back.positionMs)
        assertEquals(null, back.currentId)
    }
}
