package katas.ex04

import kotlin.math.absoluteValue

// 1. value class: an amount in grosze. +, comparisons and equality must work.
@JvmInline value class Grosze(val value: Long) {
    operator fun plus(other: Grosze): Grosze = Grosze(value + other.value)
    operator fun compareTo(other: Grosze): Int = value.compareTo(other.value)

    /** 1349 → "13,49 zł" */
    override fun toString(): String {
        val sign = if (value < 0) "-" else ""
        val amount = value.absoluteValue
        val zloty = amount / 100
        val grosze = (amount % 100).toString().padStart(2, '0')
        return "$sign$zloty,$grosze zł"
    }
}

// 2. implement with delegation: class CountingSet<T>(...) : MutableSet<T> by ...
class CountingSet<T>(private val inner: MutableSet<T> = HashSet()) : MutableSet<T> by inner {
    var addAttempts: Int = 0
        private set

    override fun add(element: T): Boolean {
        addAttempts++
        return inner.add(element)
    }

    override fun addAll(elements: Collection<T>): Boolean {
        addAttempts += elements.size
        return inner.addAll(elements)
    }
}

// 3. add variance modifiers
class Box<out T>(val value: T)
class Sink<in T> {
    val received = mutableListOf<Any?>()
    fun put(item: T) {
        received += item
    }
}

// 4.
inline fun <reified T> List<*>.firstOfType(): T? = find { it is T } as T?

// 5. a regular class, not a data class
class PatientKey(pesel: String) {
    private val normalizedPesel = pesel.lowercase().replace(" ", "")

    override fun equals(other: Any?): Boolean =
        other is PatientKey && normalizedPesel == other.normalizedPesel

    override fun hashCode(): Int = normalizedPesel.hashCode()
}

// 6.
class Report(private val factory: () -> String) {
    val summary: String by lazy { factory() }
}

