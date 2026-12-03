package com.example.midad

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/** A failed subscription ends only its inner flow; the retry/day trigger stays subscribed. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <K, T> retryableStorageFlow(
    trigger: Flow<K>, fallback: T, onFailure: (Throwable) -> Unit, source: (K) -> Flow<T>,
): Flow<T> = trigger.flatMapLatest { key ->
    flow { emitAll(source(key)) }.catch { error ->
        if (error is CancellationException) throw error
        onFailure(error)
        emit(fallback)
    }
}
