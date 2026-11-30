package katas.ex03

/**
 * A cache limited to [capacity] entries. `get` and `put` must run in O(1).
 * When there is no space, `put` removes the least recently used key.
 */
class LruCache<K, V>(private val capacity: Int) {
    private val map: HashMap<K, Node<K, V>> = HashMap()
    private val head = Node<K, V>(null, null)
    private val tail = Node<K, V>(null, null)

    init {
        require(capacity >= 0) { "capacity must be >= 0" }
        head.next = tail
        tail.prev = head
    }

    val size: Int get() = map.size

    operator fun get(key: K): V? {
        val node = map[key] ?: return null
        moveToFront(node)
        return node.value
    }

    fun put(key: K, value: V) {
        if (capacity == 0) return

        val existingNode = map[key]
        if (existingNode != null) {
            existingNode.value = value
            moveToFront(existingNode)
            return
        }

        if (size == capacity) {
            val lru = checkNotNull(tail.prev)
            removeNode(lru)
            lru.key?.let { map.remove(it) }
        }

        val newNode = Node(key, value)
        insertAtFront(newNode)
        map[key] = newNode
    }

    /** Keys from least to most recently used. */
    fun keysInOrder(): List<K> {
        val result = ArrayList<K>(map.size)
        var current = tail.prev
        while (current != null && current != head) {
            current.key?.let { result.add(it) }
            current = current.prev
        }
        return result
    }

    private fun moveToFront(node: Node<K, V>) {
        removeNode(node)
        insertAtFront(node)
    }

    private fun removeNode(node: Node<K, V>) {
        node.prev?.next = node.next
        node.next?.prev = node.prev
    }

    private fun insertAtFront(node: Node<K, V>) {
        node.next = head.next
        node.prev = head
        head.next?.prev = node
        head.next = node
    }

    /** A list node. `key` and `value` are `null` in the `head` and `tail` sentinels. */
    private class Node<K, V>(
        val key: K?,
        var value: V?,
        var prev: Node<K, V>? = null,
        var next: Node<K, V>? = null,
    )
}
