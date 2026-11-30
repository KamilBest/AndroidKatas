# ex03 · LRU cache in O(1)

**Difficulty:** medium · **Time:** 30 min · **Category:** Algorithms · data structures · **Type:** implement

## Goal
Write an LRU (least recently used) cache where `get` and `put` take constant time, O(1), no matter how many entries the cache holds. Build the data structure yourself.

A cache keeps a limited number of values in memory so the app doesn't load them again (for example decoded images or API responses). When the cache is full and a new value comes in, one old value must go. An LRU cache removes the one that was read or written the longest time ago.

Example with capacity 2: `put(a)`, `put(b)`, `get(a)`, `put(c)`. Now `b` is removed, because `a` was used more recently. `keysInOrder()` returns `[a, c]`.

- **Code:** `src/main/kotlin/katas/ex03/LruCache.kt`
- **Tests:** `src/test/kotlin/katas/ex03/LruCacheTest.kt`
- **Run:** `./gradlew :ex03-data-structures:test`

## Task
Implement `LruCache<K, V>(capacity)`. Keep the public functions that are there; you can add private classes and fields.

1. **`get(key)`** (used as `cache[key]`): return the value, or `null` when the key is not in the cache. Reading a key makes it the most recently used one.
2. **`put(key, value)`**: add the value. If the key is already there, replace its value and make it the most recently used. If the key is new and the cache is full, first remove the least recently used key.
3. **`size`**: the number of entries in the cache.
4. **`keysInOrder()`**: return all keys from the least recently used to the most recently used.
5. **Capacity 0** is allowed: such a cache never stores anything, so `get` always returns `null` and `size` is 0.
6. **Speed:** `get` and `put` must not loop over the entries. One test runs 200,000 operations on a cache of 1,000 entries, and a version that searches a list on every call is too slow for it. `keysInOrder()` may walk over all keys.

Don't use `LinkedHashMap` with access order (see below). It already is an LRU cache, so it would skip the point of the task.

**Extra (optional):** make a thread-safe version and explain why switching to `ConcurrentHashMap` alone is not enough.

## Background

### Big O and why one structure is not enough
O(1) ("constant time") means the cost of an operation does not grow with the number of entries. O(n) means it grows in proportion to it: looking for an element in a list of 1,000 items can take 1,000 steps.

An LRU cache needs two things fast:
- **Find an entry by key.** A hash map (`HashMap`) does this in O(1) on average.
- **Keep the usage order** and move an entry to the "most recent" end, or remove the oldest one. A **doubly linked list** does this in O(1): each node knows its previous and next node, so you can unlink a node and insert it at the end by changing a few references, without shifting other elements (as an `ArrayList` would).

Together: the map goes from a key to its list node, and the list keeps the order. Every operation is "find the node in the map, then change a few links".

```kotlin
class Node(val key: String, var value: Int) {
    var prev: Node? = null
    var next: Node? = null
}

val index = HashMap<String, Node>()
index["a"] = Node("a", 1)     // O(1)
val node = index["a"]         // O(1), null when missing
index.remove("a")             // O(1)

// Unlink a node from a doubly linked list: two references change
node?.prev?.next = node?.next
node?.next?.prev = node?.prev
```

Read more: [Doubly linked list (Wikipedia)](https://en.wikipedia.org/wiki/Doubly_linked_list), [Kotlin: map-specific operations](https://kotlinlang.org/docs/map-operations.html)

### Sentinel nodes
In a linked list, the first and last node are special cases: the first has no `prev`, the last has no `next`, and an empty list has neither. Every operation then needs extra `if`s. A common trick is two fake nodes, `head` and `tail`, that are always there and hold no data. Real nodes always sit between them, so every real node has both neighbours and the `if`s disappear. The oldest entry is `head.next`, the newest is `tail.prev`.

### Generics in your own class
`LruCache<K, V>` is generic: `K` and `V` are type parameters that the caller chooses (`LruCache<String, Int>`). Inside the class you use `K` and `V` like normal types, also in private helper classes, for example a node that holds a `K` and a `V`. A class nested inside another class (without `inner`) can't see the outer `K` and `V`, so give it its own type parameters.

Read more: [Generics](https://kotlinlang.org/docs/generics.html), [Nested and inner classes](https://kotlinlang.org/docs/nested-classes.html)

### `LinkedHashMap` with access order
The JDK already has this structure: `LinkedHashMap(initialCapacity, loadFactor, accessOrder = true)` is a hash map with a linked list inside, and with `accessOrder` set to `true` each `get` moves the entry to the end. Together with `removeEldestEntry` it is a ready LRU cache. It is good to know it exists, and to know how it works inside, which is what this task practises.

Read more: [Java: LinkedHashMap](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/LinkedHashMap.html)
