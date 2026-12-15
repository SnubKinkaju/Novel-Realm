package com.novelrealm.mobile.core.ui.image

import coil3.EventListener
import coil3.network.HttpException
import coil3.request.ErrorResult
import coil3.request.ImageRequest

/** The host of an address, found anywhere in the text of the data of a request, a wrapper of the address included. */
private val HOST = Regex("""https?://([^/?#:\s)]+)""")

/**
 * Writes each image that failed to load to [log], with its host and what went wrong, the status the host answered or
 * the error of the network, since Coil keeps its failures to itself. As Mihon's DebugLogger, it serves the builds that
 * log verbosely.
 */
class BrokenImageLog(private val log: (String) -> Unit) : EventListener() {

    override fun onError(request: ImageRequest, result: ErrorResult) = log(brokenImage(request.data, result.throwable))
}

/** The line [BrokenImageLog] writes for the image of [data] that failed with [error]. */
internal fun brokenImage(data: Any, error: Throwable): String {
    val host = HOST.find(data.toString())?.groupValues?.get(1) ?: data.toString()
    val cause = (error as? HttpException)?.let { "HTTP ${it.response.code}" } ?: error.toString()

    return "Image of $host failed: $cause"
}
