package com.opentune.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueLandingTest {

    @Test
    fun theBoundaryIsFollowedAfterSongsBeforeItAreRemoved() {
        // A long queue was landing up to "c" (expected at index 2) when two
        // earlier songs were removed. Inserting at the old place would put the
        // rest of the list behind the song playing, to come round again.
        val queue = mutableListOf("a", "b", "c", "d", "e")
        queue.removeAt(0)
        queue.removeAt(0)
        assertEquals(0, findBoundary(queue.size, queue::get, "c", around = 3))
    }

    @Test
    fun aBoundaryGoneStopsTheLanding() {
        val queue = listOf("a", "b", "c")
        assertNull(findBoundary(queue.size, queue::get, "zz", around = 3))
        assertNull(findBoundary(0, { "a" }, "a", around = 1))
    }

    @Test
    fun duplicatesTakeTheNearestToTheExpectedPlace() {
        val queue = listOf("a", "b", "a", "c", "a")
        // Expected after the third song (index 2): the "a" at 2, not the first or last.
        assertEquals(2, findBoundary(queue.size, queue::get, "a", around = 3))
        // Expected after the fifth: the last one.
        assertEquals(4, findBoundary(queue.size, queue::get, "a", around = 5))
    }

    @Test
    fun anOccurrenceAfterTheExpectedPlaceIsStillFound() {
        val queue = listOf("x", "a")
        assertEquals(1, findBoundary(queue.size, queue::get, "a", around = 1))
    }
}
