package katas.ex03

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LruCacheTest {

    @Test fun `when full, put removes the least recently used key`() {
        val cache = LruCache<String, Int>(2)
        cache.put("a", 1)
        cache.put("b", 2)
        assertEquals(1, cache["a"])          // reading a makes it the most recent, so b is now the oldest

        cache.put("c", 3)                    // no room: b is removed

        assertNull(cache["b"])
        assertEquals(listOf("a", "c"), cache.keysInOrder())
        assertEquals(2, cache.size)
    }

    @Test fun `put on an existing key replaces the value and makes the key the most recent`() {
        val cache = LruCache<String, Int>(2)
        cache.put("a", 1)
        cache.put("b", 2)
        cache.put("a", 10)                   // a is now the most recent, b the oldest

        cache.put("c", 3)                    // no room: b is removed, not a

        assertEquals(10, cache["a"])
        assertNull(cache["b"])
    }

    @Test fun `a cache with capacity 0 stores nothing`() {
        val cache = LruCache<Int, Int>(0)

        cache.put(1, 1)

        assertNull(cache[1])
        assertEquals(0, cache.size)
    }

    // 200,000 operations: fast with O(1) get and put, too slow when each call searches a list.
    @Test fun `many operations finish quickly and the size stays at capacity`() {
        val cache = LruCache<Int, Int>(1000)

        repeat(200_000) { cache.put(it, it); cache[it / 2] }

        assertEquals(1000, cache.size)
    }
}
