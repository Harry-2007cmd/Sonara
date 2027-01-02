package dev.sonara.player.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class QueueOpsTest {

    private data class Item(val id: Long, val label: String)

    @Test
    fun `insertAt handles start middle end out of range and empty input`() {
        val base = listOf(Item(1, "a"), Item(2, "b"), Item(3, "c"))
        val incoming = listOf(Item(9, "x"), Item(10, "y"))

        assertEquals(listOf(9L, 10L, 1L, 2L, 3L), QueueOps.insertAt(base, 0, incoming).map { it.id })
        assertEquals(listOf(1L, 9L, 10L, 2L, 3L), QueueOps.insertAt(base, 1, incoming).map { it.id })
        assertEquals(listOf(1L, 2L, 3L, 9L, 10L), QueueOps.insertAt(base, base.size, incoming).map { it.id })

        // Out of range indices are coerced to the nearest valid position.
        assertEquals(listOf(9L, 10L, 1L, 2L, 3L), QueueOps.insertAt(base, -5, incoming).map { it.id })
        assertEquals(listOf(1L, 2L, 3L, 9L, 10L), QueueOps.insertAt(base, 99, incoming).map { it.id })

        // Empty input returns the original list.
        val unchanged = QueueOps.insertAt(base, 1, emptyList())
        assertSame(base, unchanged)
    }

    @Test
    fun `remove out of range returns original`() {
        val base = listOf(Item(1, "a"), Item(2, "b"))

        assertSame(base, QueueOps.remove(base, -1))
        assertSame(base, QueueOps.remove(base, 2))
        assertSame(base, QueueOps.remove(base, 100))
    }

    @Test
    fun `remove valid index removes only that item`() {
        val base = listOf(Item(1, "a"), Item(2, "b"), Item(3, "c"))

        assertEquals(listOf(2L, 3L), QueueOps.remove(base, 0).map { it.id })
        assertEquals(listOf(1L, 3L), QueueOps.remove(base, 1).map { it.id })
        assertEquals(listOf(1L, 2L), QueueOps.remove(base, 2).map { it.id })
    }

    @Test
    fun `move reorders correctly and is stable for equal indices or out of range`() {
        val base = listOf(Item(1, "a"), Item(2, "b"), Item(3, "c"), Item(4, "d"))

        assertEquals(listOf(2L, 3L, 1L, 4L), QueueOps.move(base, 0, 2).map { it.id })
        assertEquals(listOf(1L, 4L, 2L, 3L), QueueOps.move(base, 3, 1).map { it.id })

        // Equal indices: no change.
        assertSame(base, QueueOps.move(base, 2, 2))

        // Out of range: no change.
        assertSame(base, QueueOps.move(base, -1, 2))
        assertSame(base, QueueOps.move(base, 1, -1))
        assertSame(base, QueueOps.move(base, 10, 2))
        assertSame(base, QueueOps.move(base, 1, 10))
    }

    @Test
    fun `removeByIds removes every matching song and returns original when nothing matches`() {
        val base = listOf(Item(1, "a"), Item(2, "b"), Item(3, "c"), Item(2, "d"))

        assertEquals(listOf(1L, 3L), QueueOps.removeByIds(base, setOf(2L)) { it.id }.map { it.id })
        assertEquals(listOf(1L), QueueOps.removeByIds(base, setOf(2L, 3L)) { it.id }.map { it.id })
        assertEquals(emptyList<Item>(), QueueOps.removeByIds(base, setOf(1L, 2L, 3L)) { it.id })

        assertSame(base, QueueOps.removeByIds(base, emptySet()) { it.id })
        assertSame(base, QueueOps.removeByIds(base, setOf(99L)) { it.id })
    }

    @Test
    fun `ensureUniqueById keeps first occurrence`() {
        val items = listOf(
            Item(1, "first-1"),
            Item(2, "first-2"),
            Item(1, "second-1"),
            Item(3, "first-3"),
            Item(2, "second-2"),
            Item(1, "third-1"),
        )

        val unique = QueueOps.ensureUniqueById(items) { it.id }

        assertEquals(listOf(1L, 2L, 3L), unique.map { it.id })
        assertEquals(listOf("first-1", "first-2", "first-3"), unique.map { it.label })
    }

    @Test
    fun `ensureUniqueById on empty or already unique list`() {
        val empty = emptyList<Item>()
        assertSame(empty, QueueOps.ensureUniqueById(empty) { it.id })

        val unique = listOf(Item(1, "a"), Item(2, "b"))
        val result = QueueOps.ensureUniqueById(unique) { it.id }
        assertEquals(unique, result)
    }

    @Test
    fun `explicitUpcomingIds keeps only explicitly queued songs after current index`() {
        val playback = listOf(1L, 2L, 3L, 4L, 5L)
        // User explicitly queued songs 4 and 2 while playing 1 (playback order follows list order).
        assertEquals(listOf(2L, 4L), QueueOps.explicitUpcomingIds(playback, setOf(2L, 4L), currentIndex = 0))
        // Song 2 has started playing, so only upcoming song 4 remains in the explicit queue.
        assertEquals(listOf(4L), QueueOps.explicitUpcomingIds(playback, setOf(2L, 4L), currentIndex = 1))
        assertEquals(emptyList<Long>(), QueueOps.explicitUpcomingIds(playback, emptySet(), currentIndex = 0))
        assertEquals(emptyList<Long>(), QueueOps.explicitUpcomingIds(emptyList(), setOf(2L), currentIndex = 0))
        assertEquals(emptyList<Long>(), QueueOps.explicitUpcomingIds(playback, setOf(1L), currentIndex = 0))
    }

    @Test
    fun notIn_skipsQueuedAndRepeatedIds() {
        val result = QueueOps.notIn(listOf(1L, 2L), listOf(2L, 3L, 3L, 4L)) { it }
        assertEquals(listOf(3L, 4L), result)
    }
}
