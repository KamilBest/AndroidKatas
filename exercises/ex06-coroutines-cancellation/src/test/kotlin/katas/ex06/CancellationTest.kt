package katas.ex06

import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Job

/** Keeps the registered callback, so a test can call it, and records whether the request was cancelled. */
class FakeLocationClient : LocationClient {
    var callback: LocationCallback? = null
    var cancelled = false
    override fun requestLocation(callback: LocationCallback): RequestHandle {
        this.callback = callback
        return RequestHandle { cancelled = true }
    }
}

class CancellationTest {

    // Step 1: awaitLocation

    @Test fun `awaitLocation returns the location from the callback`() = runTest {
        val client = FakeLocationClient()
        val result = async { client.awaitLocation() }
        runCurrent() // let awaitLocation register its callback

        client.callback!!.onLocation(Location(52.2, 21.0))

        assertEquals(Location(52.2, 21.0), result.await())
    }

    @Test fun `awaitLocation throws the error from the callback`() = runTest {
        val client = FakeLocationClient()
        val result = async { runCatching { client.awaitLocation() } }
        runCurrent()

        client.callback!!.onError(IOException("gps off"))

        assertTrue(result.await().exceptionOrNull() is IOException)
    }

    @Test fun `awaitLocation cancels the request when the coroutine is cancelled`() = runTest {
        val client = FakeLocationClient()
        val job = launch { client.awaitLocation() }
        runCurrent()

        job.cancelAndJoin()

        assertTrue(client.cancelled, "handle.cancel() was not called")
        client.callback!!.onLocation(Location(0.0, 0.0)) // a late callback must not crash
    }

    // Step 2: BatchProcessor

    @Test fun `the CPU loop stops at the next item after cancellation`() = runTest {
        var job: Job? = null
        var seen = 0
        var finished = false
        // The 3rd item cancels the coroutine, so the 4th must never be processed.
        val processor = BatchProcessor { seen++; if (seen == 3) job!!.cancel() }

        job = launch { processor.process((1..10).toList()); finished = true }
        job.join()

        assertEquals(3, seen, "the loop kept running after cancel()")
        assertEquals(false, finished, "process() should end with CancellationException")
    }

    // Step 3: Uploader

    @Test fun `the lock is released even when the upload is cancelled`() = runTest {
        val log = mutableListOf<String>()
        val api = object : UploadApi {
            override suspend fun acquireLock() { log += "lock" }
            override suspend fun upload(file: String) { delay(10_000); log += "uploaded" }
            override suspend fun releaseLock() { delay(100); log += "release" } // suspends, so it needs NonCancellable
        }
        val job = launch { Uploader(api).upload("scan.pdf") }
        advanceTimeBy(1_000) // the upload is still running

        job.cancelAndJoin()

        assertEquals(listOf("lock", "release"), log)
    }

    // Step 4: StatusPoller

    @Test fun `the poller retries after IOException and stops when cancelled`() = runTest {
        var calls = 0
        val api = object : StatusApi {
            override suspend fun isDone(): Boolean { calls++; throw IOException("offline") }
        }
        val job = launch { StatusPoller(api, intervalMs = 1_000).pollUntilDone() }

        advanceTimeBy(3_500)
        assertEquals(4, calls, "should ask at 0, 1000, 2000 and 3000 ms")

        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        advanceTimeBy(10_000)
        assertEquals(4, calls, "polling continued after cancel")
    }

    @Test fun `the poller returns when the status is done`() = runTest {
        var calls = 0
        val api = object : StatusApi { override suspend fun isDone() = ++calls == 3 }

        StatusPoller(api, 500).pollUntilDone()

        assertEquals(1_000, currentTime, "done on the 3rd call, after two waits of 500 ms")
    }
}
