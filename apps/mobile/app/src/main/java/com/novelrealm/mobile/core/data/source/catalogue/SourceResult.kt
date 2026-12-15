package com.novelrealm.mobile.core.data.source.catalogue

import kotlin.coroutines.cancellation.CancellationException

/**
 * What a call to a source gave, or what it threw: a source parses pages it does not control, so any exception may come
 * out of it, as Mihon's screens catch. A cancellation is not a failure of the source and goes on.
 */
suspend fun <T> sourceResult(call: suspend () -> T): Result<T> {
    val result = runCatching { call() }
    val failure = result.exceptionOrNull()

    if (failure is CancellationException) throw failure

    return result
}
