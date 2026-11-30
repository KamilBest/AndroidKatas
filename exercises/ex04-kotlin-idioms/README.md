# ex04 · Kotlin idioms: value class, delegation, generics

**Difficulty:** medium · **Time:** 45 min · **Category:** Kotlin · language features · **Type:** implement

## Goal
`Idioms.kt` has six small classes and functions to finish. Each one takes a few lines and practises one Kotlin feature you meet in almost every Android codebase: value classes, class delegation, variance of generic types, `reified` type parameters, `equals`/`hashCode` and lazy properties.

- **Code:** `src/main/kotlin/katas/ex04/Idioms.kt`
- **Tests:** `src/test/kotlin/katas/ex04/IdiomsTest.kt`
- **Run:** `./gradlew :ex04-kotlin-idioms:test`

**The tests do not compile with the starter code.** `IdiomsTest` uses `CountingSet` as a `MutableSet`, assigns a `Box<String>` to a `Box<Any>` and calls `firstOfType<String>()`. None of this is valid Kotlin until you change the declarations in steps 2, 3 and 4. Do those declarations first (the function bodies can stay `TODO()` for now). After that the whole file compiles, and each failing test tells you which step is left.

## Task
Work in `Idioms.kt`. Keep the names that are already there, because the tests use them.

1. **`Grosze`: make it a value class.**
   - Change `class Grosze` into a value class (`@JvmInline value class`).
   - Implement `plus`: `Grosze(1250) + Grosze(99)` equals `Grosze(1349)`.
   - Implement the comparison: `Grosze(5) < Grosze(7)` is `true`. You can keep the `compareTo` operator that is there, or implement `Comparable<Grosze>` instead.
   - Implement `toString()`: the amount in złoty, a comma, always two digits after it, then a space and `zł`. `Grosze(1349)` is `"13,49 zł"`, `Grosze(5)` is `"0,05 zł"` and `Grosze(-150)` is `"-1,50 zł"`.
   - You don't need to write `equals`. A value class already compares by the value it wraps.

2. **`CountingSet<T>`: a set that counts add attempts, built with delegation.**
   - Make `CountingSet<T>` implement `MutableSet<T>` by delegating to a set it keeps inside (for example a `HashSet`), with Kotlin's `by` keyword. The test creates it as `CountingSet()`, so the constructor must work without arguments (a default value is fine).
   - Count every attempt to add, also when the element is already in the set. `addAll` counts each element it gets. After `add("a")`, `add("a")` and `addAll(listOf("b", "c"))`, `addAttempts` is `4`.
   - Everything else (`remove`, `size`, `contains`, iterating) must work like in a normal set. Don't write those methods yourself: delegation provides them.
   - Don't extend `HashSet`. The *Class delegation* section below explains why.

3. **`Box` and `Sink`: add variance.**
   - Add a variance modifier (`out` or `in`) to the type parameter of `Box`, so that a `Box<String>` can be assigned to a variable of type `Box<Any>`.
   - Add a variance modifier to the type parameter of `Sink`, so that a `Sink<Any>` can be assigned to a variable of type `Sink<String>`.
   - Nothing else in these two classes changes. The test for this step passes as soon as it compiles.

4. **`firstOfType`: use a `reified` type parameter.**
   - Change the declaration to `inline fun <reified T> List<*>.firstOfType(): T?`.
   - Return the first element whose type is `T`, or `null` if there is none. For `listOf(1, "a", 2.0, "b")`: `firstOfType<String>()` is `"a"`, `firstOfType<Double>()` is `2.0`, and `firstOfType<Long>()` is `null` (`1` is an `Int`, not a `Long`).

5. **`PatientKey`: write `equals` and `hashCode` yourself.**
   - Two keys are equal when their `pesel` texts are the same after removing spaces and ignoring letter case. `PatientKey("ab c")` equals `PatientKey("ABC")`, and `PatientKey("440514 01359")` equals `PatientKey("44051401359")`.
   - `hashCode` must follow the same rule: equal keys must have equal hash codes. Without that, `HashSet` and `HashMap` can't find the key. The test checks this with `in hashSetOf(...)`.
   - Keep it a regular `class`, not a `data class`. A data class would generate an `equals` that compares the raw texts.

6. **`Report.summary`: compute it lazily.**
   - `factory` is slow, so `summary` must call it only the first time someone reads `summary`. Creating a `Report` must not call it, and later reads return the stored result without calling it again.
   - Use Kotlin's `lazy` instead of writing the caching yourself.

**Extra (optional):** in Android Studio or IntelliJ open *Tools → Kotlin → Show Kotlin Bytecode*, click *Decompile*, and check how `Grosze` looks as a function parameter, as `Grosze?` and inside a `List<Grosze>`. In which of these is it a plain `long`, and where is an object created?

## Background

### Value classes
A value class wraps exactly one value and gives it its own type. `Grosze(150)` and a plain `Long` can't be mixed up by accident, because for the compiler they are different types. At runtime the wrapper usually disappears and the JVM works with a plain `long`, so there is no extra object to allocate. An object is created ("boxing") only when the value is used as a nullable type (`Grosze?`), as a generic type argument (`List<Grosze>`) or as an interface (`Comparable<Grosze>`). A value class gets `equals` and `hashCode` based on the wrapped value, and it can have methods and operators and implement interfaces.

```kotlin
@JvmInline
value class Meters(val value: Int) : Comparable<Meters> {
    operator fun plus(other: Meters) = Meters(value + other.value)
    override fun compareTo(other: Meters) = value.compareTo(other.value)
}

Meters(2) + Meters(3) == Meters(5)   // true, equals compares the wrapped Int
Meters(2) < Meters(3)                // true, uses compareTo
```

Read more: [Inline value classes](https://kotlinlang.org/docs/inline-classes.html), [Operator overloading](https://kotlinlang.org/docs/operator-overloading.html)

### Class delegation (`by`)
`class A : SomeInterface by inner` means: `A` implements `SomeInterface`, and every method of that interface that you don't write yourself is passed on to the object `inner`. You override only the methods whose behaviour you want to change.

Why not `class CountingSet<T> : HashSet<T>()` with `add` and `addAll` overridden? Because then your class depends on how `HashSet` works inside. `HashSet.addAll` calls `add` for every element, so with both methods overridden each element of `addAll` would be counted twice. You would have to know that detail, and it could change in another JDK version. With delegation, `inner.addAll(...)` calls the `add` of the inner set, not yours, so each of your methods counts exactly what you tell it to. This is the "prefer composition over inheritance" rule.

```kotlin
class LoggingList<T>(
    private val inner: MutableList<T> = mutableListOf(),
) : MutableList<T> by inner {
    override fun add(element: T): Boolean {
        println("add $element")
        return inner.add(element)
    }
    // get, remove, size and the rest go straight to `inner`
}
```

Read more: [Delegation](https://kotlinlang.org/docs/delegation.html)

### Variance: `out T` and `in T`
By default a generic class is *invariant*: even though `String` is a subtype of `Any`, a `Box<String>` is not a `Box<Any>`. The compiler doesn't allow it because it doesn't know what the class does with `T`. If a class could both give out and take in a `T`, treating a box of strings as a box of anything would let someone put an `Int` into it.

A variance modifier is a promise about how the class uses `T`, and the compiler checks it:

- **`out T` (covariance):** the class only *produces* `T`. It returns `T` (from functions or `val` properties) but never takes `T` as a parameter. Then a `Producer<String>` can be used where a `Producer<Any>` is expected: everything it gives out is a `String`, and every `String` is also an `Any`. Kotlin's read-only `List<out E>` works like this.
- **`in T` (contravariance):** the class only *consumes* `T`. It takes `T` as a parameter but never returns it. Then a `Consumer<Any>` can be used where a `Consumer<String>` is expected: something that accepts any value surely accepts a `String`. `Comparable<in T>` works like this.

If you mark `T` as `out` and then use it as a function parameter (or the other way round), the code doesn't compile. A short way to remember it: producer `out`, consumer `in`.

```kotlin
interface Source<out T> { fun next(): T }        // only returns T
interface Target<in T> { fun put(item: T) }      // only takes T

val strings: Source<String> = ...
val anything: Source<Any> = strings              // OK thanks to `out`

val anyTarget: Target<Any> = ...
val stringTarget: Target<String> = anyTarget     // OK thanks to `in`
```

Read more: [Generics: declaration-site variance](https://kotlinlang.org/docs/generics.html#declaration-site-variance)

### `inline` functions and `reified` type parameters
On the JVM, type arguments of generics are erased when the code is compiled (*type erasure*). Inside a normal `fun <T> foo()`, nobody knows at runtime what `T` is, so `it is T` doesn't compile.

An `inline` function isn't called like a normal function: the compiler copies its body into every place that calls it. At each of those places the real type is known. If you also mark the type parameter as `reified`, the compiler puts that real type into the copied code, so inside the function you can write `it is T`, `it as T` or `T::class`. `reified` is allowed only on type parameters of `inline` functions.

```kotlin
inline fun <reified T> List<*>.countOfType(): Int = count { it is T }

listOf(1, "a", 2, "b").countOfType<Int>()   // 2
```

Read more: [Inline functions](https://kotlinlang.org/docs/inline-functions.html), [Reified type parameters](https://kotlinlang.org/docs/inline-functions.html#reified-type-parameters), [Type erasure](https://kotlinlang.org/docs/generics.html#type-erasure)

### `equals` and `hashCode`
In Kotlin `a == b` calls `a.equals(b)`. A regular class inherits `equals` from `Any`, which only checks if both sides are the same object. A `data class` generates an `equals` that compares the constructor properties exactly as they are.

When you write your own `equals`, you must also write `hashCode`, and they must agree: if `a == b`, then `a.hashCode() == b.hashCode()`. `HashSet` and `HashMap` first use `hashCode` to choose a bucket, and only then call `equals` on the elements in that bucket. If two equal keys have different hash codes, the lookup goes to the wrong bucket and doesn't find the key, even though `equals` would say they are equal. Base both functions on the same values to keep them consistent.

```kotlin
class Email(val value: String) {
    override fun equals(other: Any?) =
        other is Email && other.value.equals(value, ignoreCase = true)

    override fun hashCode() = value.lowercase().hashCode()
}
```

Read more: [Equality](https://kotlinlang.org/docs/equality.html), [The `hashCode` contract (Java docs)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Object.html#hashCode())

### Lazy properties
`val x by lazy { ... }` is a *delegated property*: the code in the braces runs the first time someone reads `x`, and the result is stored and returned on every later read. By default `lazy` is thread-safe: when two threads read `x` at the same time, the code still runs only once. Compare it with the other two ways of writing a property: `val x = compute()` runs `compute()` once, right when the object is created, and `val x get() = compute()` runs it on every read.

```kotlin
class Settings(private val load: () -> String) {
    val config: String by lazy { load() }   // load() runs on the first read only
}
```

Read more: [Lazy properties](https://kotlinlang.org/docs/delegated-properties.html#lazy-properties)
