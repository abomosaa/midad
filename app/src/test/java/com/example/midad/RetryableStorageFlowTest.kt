package com.example.midad

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RetryableStorageFlowTest {
    @Test fun failedStorageSubscriptionRecoversOnRetryAndContinuesLiveUpdates() = runTest {
        val retry = MutableStateFlow(0)
        val database = MutableStateFlow(7)
        val seen = mutableListOf<Int>()
        val failures = mutableListOf<Throwable>()
        var subscriptions = 0
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            retryableStorageFlow(retry, -1, failures::add) { signal ->
                subscriptions++
                if (signal == 0) flow { emit(3); throw IOException("Temporary storage failure") } else database
            }.collect { seen += it }
        }
        runCurrent()
        assertEquals(listOf(3, -1), seen)
        assertEquals(1, failures.size)
        retry.value++
        runCurrent()
        assertEquals(2, subscriptions)
        assertEquals(7, seen.last())
        database.value = 8
        runCurrent()
        assertEquals(listOf(3, -1, 7, 8), seen)
        job.cancel()
    }

    @Test fun synchronousSourceFactoryAndOnEachFailuresAlsoLeaveRetryAlive() = runTest {
        val retry = MutableStateFlow(0)
        val seen = mutableListOf<Int>()
        var failures = 0
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            retryableStorageFlow(retry, -1, { failures++ }) { signal ->
                if (signal == 0) throw IOException("Could not open storage")
                flow { emit(signal) }.onEach { if (signal == 1) throw IOException("Could not read streak") }
            }.collect { seen += it }
        }
        runCurrent()
        assertEquals(listOf(-1), seen)
        retry.value = 1
        runCurrent()
        assertEquals(listOf(-1, -1), seen)
        retry.value = 2
        runCurrent()
        assertEquals(listOf(-1, -1, 2), seen)
        assertEquals(2, failures)
        job.cancel()
    }

    @Test fun cancellationIsNeverReportedAsAStorageFailureOrFallback() = runTest {
        var errors = 0
        val seen = mutableListOf<Int>()
        var started = false
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            retryableStorageFlow(MutableStateFlow(0), -1, { errors++ }) {
                flow<Int> { started = true; awaitCancellation() }
            }.collect { seen += it }
        }
        runCurrent()
        assertTrue(started)
        job.cancel()
        runCurrent()
        assertTrue(job.isCancelled)
        assertTrue(seen.isEmpty())
        assertEquals(0, errors)
    }
}
