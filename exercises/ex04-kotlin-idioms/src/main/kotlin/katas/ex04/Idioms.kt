package katas.ex04

// Step 1: make this a value class. Implement +, the comparison and toString; equality comes from the value class.
class Grosze(val value: Long) {
    operator fun plus(other: Grosze): Grosze = TODO()
    operator fun compareTo(other: Grosze): Int = TODO()
    /** 1349 → "13,49 zł" */
    override fun toString(): String = TODO()
}

// Step 2: implement MutableSet<T> with delegation: class CountingSet<T>(...) : MutableSet<T> by ...
class CountingSet<T> {
    var addAttempts: Int = 0
        private set
}

// Step 3: add a variance modifier (out or in) to T in Box and in Sink.
class Box<T>(val value: T)
class Sink<T> {
    val received = mutableListOf<Any?>()
    fun put(item: T) { received += item }
}

// Step 4: change this into an inline function with a reified type parameter T that returns T?.
fun List<*>.firstOfType(): Nothing = TODO("make this an inline fun <reified T>")

// Step 5: keep it a regular class (not a data class) and override equals and hashCode.
class PatientKey(val pesel: String)

// Step 6: compute summary lazily, on the first read only.
class Report(private val factory: () -> String) {
    val summary: String get() = TODO("lazy")
}
