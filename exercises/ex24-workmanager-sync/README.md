# ex24 · WorkManager: background sync

**Difficulty:** medium · **Time:** 45 min · **Category:** Android · WorkManager · **Type:** implement

## Goal
A patient sent a claim with no signal, so it went into a local queue (an *outbox*). When the network is back, WorkManager must send it, even if the app is closed by then. Write the worker, its factory and the scheduling.

WorkManager runs work that must finish even if the user closes the app: it waits for its conditions (the network is available), retries later after a failure, and keeps the work across app and phone restarts.

Unsent claims wait in an `Outbox`. You write the worker that sends them and reports success, retry or failure; a factory that gives the worker its `Outbox`; and the scheduling: only with network, with a growing delay between retries, and never two syncs in the queue.

- **Code:** `src/main/kotlin/katas/ex24/SyncWorker.kt`. `Outbox` and `SyncReport` are ready in `Outbox.kt`.
- **Tests:** `src/test/kotlin/katas/ex24/SyncWorkerTest.kt` (runs on Robolectric with WorkManager's test helpers)
- **Run:** `./gradlew :ex24-workmanager-sync:testDebugUnitTest` (an Android module, so the task is `testDebugUnitTest`)

## Task
1. **`SyncWorker.doWork()`**: call `outbox.sendPending()` once, then look at the `SyncReport`:
   - `hasRetryable` is `false`: return `Result.success(...)` with output data that has the number of sent items (`report.sent`) under the key `KEY_SENT`.
   - `hasRetryable` is `true` and this is not the last attempt: return `Result.retry()`, so WorkManager runs the worker again later.
   - `hasRetryable` is `true` on the last attempt: return `Result.failure()`. `runAttemptCount` is 0 on the first run, so the last of `MAX_ATTEMPTS` attempts has `runAttemptCount == MAX_ATTEMPTS - 1`.
2. **`SyncWorkerFactory.createWorker(...)`**: when `workerClassName` is the name of `SyncWorker`, create a `SyncWorker` with the factory's `outbox`. For any other class name return `null` (WorkManager then falls back to its default way of creating workers).
3. **`SyncScheduler.syncRequest()`**: build a one-time request for `SyncWorker` that runs only when a network connection is available (`NetworkType.CONNECTED`) and retries with exponential backoff starting at 30 seconds.
4. **`SyncScheduler.schedule(workManager)`**: enqueue `syncRequest()` as unique work named `SyncWorker.UNIQUE_NAME`. If work with that name is already waiting, a second call must change nothing: the first request stays (the test checks its id).

**Extra (optional):** add a periodic sync every 6 hours (`PeriodicWorkRequest`, `ExistingPeriodicWorkPolicy.UPDATE`) and a test that only one is scheduled.

## Background

### What WorkManager is for
WorkManager is the Android library for *persistent* background work: work that must happen even if the user leaves the app, the system kills the process, or the phone restarts. It stores the work in its own database and runs it when its conditions are met. Typical uses: uploading data, syncing, sending logs. It is not for work that only matters while a screen is open (use coroutines in a `ViewModel` for that).

Read more: [Persistent work with WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent)

### Workers and `Result`
A worker is a class with the work to do. A `CoroutineWorker` has a `suspend fun doWork()`, which returns:
- `Result.success(outputData)`: done; `outputData` is a small key-value map (`workDataOf("count" to 3)`),
- `Result.retry()`: try again later; WorkManager picks the time using the backoff policy,
- `Result.failure()`: give up.

`runAttemptCount` says how many times this work has already been tried (0 on the first run). Never wait inside a worker with `delay` to retry; return `retry()` and let WorkManager schedule it.

```kotlin
class UploadWorker(
    context: Context,
    params: WorkerParameters,
    private val uploader: Uploader,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runAttemptCount                                  // 0 on the first run
        return Result.success(workDataOf("count" to 3))  // or Result.retry(), Result.failure()
    }
}
```

Read more: [Define work: Worker and Result](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work), [Threading in CoroutineWorker](https://developer.android.com/develop/background-work/background-tasks/persistent/threading/coroutineworker)

### Passing dependencies: `WorkerFactory`
WorkManager creates worker objects itself, by class name, possibly long after your app started. By default it can only call a constructor with `(Context, WorkerParameters)`. To give a worker more dependencies, you register a `WorkerFactory` in WorkManager's configuration. It gets the class name and returns the worker, or `null` to let the default factory try. With Hilt, `HiltWorkerFactory` does the same job.

```kotlin
class AppWorkerFactory(private val uploader: Uploader) : WorkerFactory() {
    override fun createWorker(context: Context, className: String, params: WorkerParameters): ListenableWorker? =
        if (className == UploadWorker::class.java.name) UploadWorker(context, params, uploader) else null
}
```

Read more: [Custom WorkManager configuration and WorkerFactory](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration)

### Requests: constraints and backoff
A `WorkRequest` describes when and how to run a worker. *Constraints* are conditions that must be true before it starts, such as an available network or a charging phone. The *backoff criteria* say how long to wait before a retry: `LINEAR` adds the same delay each time, `EXPONENTIAL` doubles it (30 s, 60 s, 120 s, ...), which is gentler on a server that is having trouble.

```kotlin
val request = OneTimeWorkRequestBuilder<UploadWorker>()
    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
    .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
    .build()
```

Read more: [Work constraints](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work#work-constraints), [Retry and backoff policy](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work#retries_backoff)

### Unique work
Many places can ask for a sync: app start, the "send" button, a network callback. `enqueueUniqueWork(name, policy, request)` makes sure there is at most one work with that name. The `ExistingWorkPolicy` says what happens when one already exists: `KEEP` leaves the existing work and ignores the new request, `REPLACE` cancels the old one and enqueues the new one, `APPEND` runs the new one after the old one.

```kotlin
WorkManager.getInstance(context)
    .enqueueUniqueWork("upload", ExistingWorkPolicy.REPLACE, request)   // or KEEP, APPEND
```

Read more: [Managing work: unique work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work#unique-work)

### Testing workers
`TestListenableWorkerBuilder` creates a worker directly, with your factory and a chosen `runAttemptCount`, so a test can call `doWork()` and check the `Result`. `WorkManagerTestInitHelper` sets up a test WorkManager that runs synchronously, so a test can enqueue work and check its state. In the test there is no network, so work with a network constraint stays `ENQUEUED`.

```kotlin
val worker = TestListenableWorkerBuilder<UploadWorker>(context)
    .setWorkerFactory(AppWorkerFactory(fakeUploader))
    .setRunAttemptCount(2)
    .build()
val result = worker.doWork()
```

Read more: [Testing worker implementation](https://developer.android.com/develop/background-work/background-tasks/testing/persistent/worker-impl), [Integration tests with WorkManager](https://developer.android.com/develop/background-work/background-tasks/testing/persistent/integration-testing)
