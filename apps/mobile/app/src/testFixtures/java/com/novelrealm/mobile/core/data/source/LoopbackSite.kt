package com.novelrealm.mobile.core.data.source

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.Closeable
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import okhttp3.OkHttpClient
import okhttp3.Request

private const val HTTP_OK = 200

/**
 * A server on the loopback for a test that runs a source on the real network interceptors, such as its rate limit:
 * [client] resolves any host to it, so that a site and the host of its covers are two hosts of one server. It answers
 * every request with [answer], an empty 200 by default, each on a thread of its own, so that an answer held back
 * holds no other.
 */
class LoopbackSite(answer: (HttpExchange) -> Unit = { it.sendResponseHeaders(HTTP_OK, -1) }) : Closeable {

    private val threads = Executors.newCachedThreadPool()

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            answer(exchange)
            exchange.close()
        }

        executor = threads
        start()
    }

    val client: OkHttpClient = OkHttpClient.Builder().dns { listOf(InetAddress.getLoopbackAddress()) }.build()

    /** The address of [host] on this server, such as `http://www.site.test:41234`. */
    fun address(host: String): String = "http://$host:${server.address.port}"

    /** How long two requests to [path] at [host] take one after the other through [sourceClient]. */
    fun twoCalls(sourceClient: OkHttpClient, host: String, path: String): Duration = calls(2, sourceClient, host, path)

    /** How long [count] requests to [path] at [host] take one after the other through [sourceClient]. */
    fun calls(count: Int, sourceClient: OkHttpClient, host: String, path: String): Duration {
        val started = System.nanoTime()

        repeat(count) { sourceClient.newCall(Request.Builder().url(address(host) + path).build()).execute().close() }

        return (System.nanoTime() - started).nanoseconds
    }

    override fun close() {
        server.stop(0)
        threads.shutdownNow()
    }
}
