// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.image

import kotlinx.coroutines.CompletableDeferred

/**
 * Runs one request per key at a time: the first caller runs `block`, the others wait for it. Once it succeeded they
 * run `block` too, to read what it left in a cache; once it failed or was cancelled, one of them runs it in its place.
 */
class ConcurrentRequests<T>(private val isSuccess: (T) -> Boolean = { true }) {
    private val requests = mutableMapOf<Any, CompletableDeferred<Boolean>>()

    suspend fun run(key: Any, block: suspend () -> T): T {
        while (true) {
            var leads = false
            val request = synchronized(requests) {
                requests.getOrPut(key) {
                    leads = true
                    CompletableDeferred()
                }
            }

            if (leads) return lead(key, request, block)

            if (request.await()) return block()
        }
    }

    private suspend fun lead(key: Any, request: CompletableDeferred<Boolean>, block: suspend () -> T): T {
        var succeeded = false

        try {
            return block().also { succeeded = isSuccess(it) }
        } finally {
            synchronized(requests) { requests -= key }
            request.complete(succeeded)
        }
    }
}
