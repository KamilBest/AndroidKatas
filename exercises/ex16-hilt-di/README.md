# ex16 · Hilt: modules, qualifiers, scopes and test replacement

**Difficulty:** medium · **Time:** 45 min · **Category:** DI · Hilt · **Type:** implement

## Goal
The app classes are ready; only the Hilt setup is missing. Add it, so that Hilt can build every object, and a test can replace a dependency with a fake.

Hilt creates your objects and passes in their dependencies, based on annotations. The app classes already exist: an API, a repository, a formatter and a ViewModel. What is missing is the setup that tells Hilt how to build each one, which ones exist only once (singletons), and how to tell apart two dependencies of the same type (`CoroutineDispatcher`).

You add Hilt modules and annotations. A ready Robolectric test asks Hilt for the objects, replaces the API with a fake, and checks what it gets.

- **Code:** `src/main/kotlin/katas/ex16/Modules.kt` (the modules and the qualifier, an empty file with notes now) and `src/main/kotlin/katas/ex16/Prescriptions.kt` (only add annotations there; don't change the logic)
- **Tests:** `src/test/kotlin/katas/ex16/HiltGraphTest.kt` (runs on Robolectric with `HiltTestApplication`)
- **Run:** `./gradlew :ex16-hilt-di:testDebugUnitTest`

**The test doesn't compile with the starter code.** It refers to `ApiModule` (the test module replaces it) and to the `@IoDispatcher` annotation, which don't exist yet. It compiles once you have done steps 1 and 2.

## Task
Put the modules and the qualifier in `Modules.kt`. Install all modules in `SingletonComponent`.

1. **`@IoDispatcher` and `DispatchersModule`.** Create a qualifier annotation `IoDispatcher`. Create `object DispatchersModule` with a `@Provides` function that returns `Dispatchers.IO` as a `CoroutineDispatcher` marked with `@IoDispatcher`.
2. **`ApiModule`.** Create `object ApiModule` with a `@Provides` function that returns `InMemoryPrescriptionApi()` as `PrescriptionApi`, as a singleton. In the test, `FakeApiModule` replaces this whole module, so the name must be exactly `ApiModule`.
3. **`DataModule`.** Create `abstract class DataModule` with a `@Binds` function that tells Hilt to use `DefaultPrescriptionsRepository` whenever someone needs a `PrescriptionsRepository`, as a singleton (the same instance every time).
4. **Annotations in `Prescriptions.kt`** (no changes to the logic):
   - `DefaultPrescriptionsRepository`: add `@Inject constructor`, and mark its `io` parameter with `@IoDispatcher`, so Hilt knows which dispatcher to pass.
   - `HeaderFormatter`: add `@Inject constructor`, without a scope annotation. It has no state, so every injection may get a new instance (the test checks that).
   - `PrescriptionsViewModel`: add `@HiltViewModel` and `@Inject constructor`.

**Extra (optional):** add a `@MainDispatcher` qualifier, and describe in a comment what goes wrong when a `@Singleton` gets an `@ActivityScoped` dependency (a "captive dependency").

## Background

### Dependency injection and Hilt
*Dependency injection* means a class gets its dependencies from outside (usually through the constructor) instead of creating them itself. ex13 does it by hand. In a big app, creating every object and passing it along by hand is a lot of code, so a library does it: Hilt (built on Dagger) reads annotations at compile time and generates the code that builds your objects.

Hilt needs to know, for every type someone asks for, how to create it:
- If you own the class, add `@Inject constructor(...)`. Hilt calls that constructor and builds its parameters the same way.
- For an interface, or a class you don't own (Retrofit, `Dispatchers.IO`), you write a **module**: a class annotated with `@Module` and `@InstallIn(SomeComponent::class)` that contains the instructions.

Read more: [Dependency injection on Android](https://developer.android.com/training/dependency-injection), [Dependency injection with Hilt](https://developer.android.com/training/dependency-injection/hilt-android)

### `@Provides` and `@Binds`
- `@Provides` is a function in a module whose body builds the object. Use it for classes you don't construct with `@Inject`. A module with only `@Provides` functions is usually an `object`.
- `@Binds` is an abstract function that maps an interface to an implementation Hilt already knows how to build (it has `@Inject constructor`). The parameter is the implementation, the return type is the interface. A module with `@Binds` must be an `abstract class` (or an interface).

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides
    @DefaultDispatcher
    fun provideDefault(): CoroutineDispatcher = Dispatchers.Default
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindUsers(impl: DefaultUserRepository): UserRepository
}

class DefaultUserRepository @Inject constructor(
    private val api: UserApi,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : UserRepository
```

Read more: [Hilt modules](https://developer.android.com/training/dependency-injection/hilt-android#hilt-modules)

### Qualifiers
Hilt finds a dependency by its type. When there are two of the same type, like two `CoroutineDispatcher`s, a *qualifier* tells them apart: an annotation class marked with `@Qualifier`, put both where the dependency is provided and where it is injected.

```kotlin
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher
```

Read more: [Provide multiple bindings for the same type](https://developer.android.com/training/dependency-injection/hilt-android#multiple-bindings)

### Components and scopes
A component is a container of objects with a lifetime: `SingletonComponent` lives as long as the app, `ActivityComponent` as long as an Activity, and so on. By default (no scope annotation) Hilt creates a new instance for every injection. A scope annotation (`@Singleton` for `SingletonComponent`) makes Hilt keep one instance for the component's whole life. Scope only what must be shared or is expensive to create; scoping a stateless class just keeps it in memory.

Read more: [Component scopes](https://developer.android.com/training/dependency-injection/hilt-android#component-scopes)

### ViewModels with Hilt
A ViewModel marked with `@HiltViewModel` and with an `@Inject constructor` can be created by Hilt. In an Activity or Fragment marked with `@AndroidEntryPoint` you then get it with `by viewModels()`, and in Compose with `hiltViewModel()`.

```kotlin
@HiltViewModel
class UserViewModel @Inject constructor(private val users: UserRepository) : ViewModel()
```

Read more: [Hilt and Jetpack: ViewModels](https://developer.android.com/training/dependency-injection/hilt-jetpack#viewmodels)

### Replacing a module in tests
In a test you often want a fake instead of the real API. `@TestInstallIn(components = [...], replaces = [SomeModule::class])` on a test module removes `SomeModule` and installs the test module instead, for all Hilt tests in the module. (`@UninstallModules` does the same for a single test class.) The test class is marked with `@HiltAndroidTest`, uses `HiltAndroidRule`, and calls `hilt.inject()` to fill its `@Inject` fields.

```kotlin
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [CoroutinesModule::class])
object TestCoroutinesModule {
    @Provides
    @DefaultDispatcher
    fun provideDefault(): CoroutineDispatcher = UnconfinedTestDispatcher()
}
```

Read more: [Hilt testing guide](https://developer.android.com/training/dependency-injection/hilt-testing)
