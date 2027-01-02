package dev.sonara.player.util

/** Pure queue helpers; kept separate from Media3 so ordering rules can be unit tested. */
object QueueOps {
    fun <T> insertAt(list: List<T>, index: Int, items: List<T>): List<T> {
        if (items.isEmpty()) return list
        val at = index.coerceIn(0, list.size)
        return list.toMutableList().apply { addAll(at, items) }
    }

    fun <T> remove(list: List<T>, index: Int): List<T> {
        if (index !in list.indices) return list
        return list.filterIndexed { i, _ -> i != index }
    }

    fun <T> removeByIds(list: List<T>, ids: Set<Long>, idOf: (T) -> Long): List<T> {
        if (ids.isEmpty() || list.isEmpty()) return list
        val filtered = list.filterNot { idOf(it) in ids }
        return if (filtered.size == list.size) list else filtered
    }

    /** The [additions] whose id is neither in [queue] nor repeated earlier in [additions]. */
    fun <T> notIn(queue: List<T>, additions: List<T>, idOf: (T) -> Long): List<T> {
        val seen = queue.mapTo(HashSet()) { idOf(it) }
        return additions.filter { seen.add(idOf(it)) }
    }

    fun <T> move(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return list
        return list.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
    }

    /**
     * Explicitly queued songs that are still upcoming, in playback order. "Upcoming" means after
     * [currentIndex]; queued songs that have started playing drop out of the visible queue.
     */
    fun explicitUpcomingIds(playbackIds: List<Long>, explicitIds: Set<Long>, currentIndex: Int): List<Long> {
        if (playbackIds.isEmpty() || explicitIds.isEmpty()) return emptyList()
        return playbackIds.withIndex()
            .filter { (index, id) -> index > currentIndex && id in explicitIds }
            .map { it.value }
    }

    fun <T> ensureUniqueById(items: List<T>, idOf: (T) -> Long): List<T> {
        if (items.isEmpty()) return items
        val seen = HashSet<Long>()
        val result = ArrayList<T>(items.size)
        var hadDuplicate = false
        for (item in items) {
            if (seen.add(idOf(item))) result.add(item) else hadDuplicate = true
        }
        return if (hadDuplicate) result else items
    }
}
