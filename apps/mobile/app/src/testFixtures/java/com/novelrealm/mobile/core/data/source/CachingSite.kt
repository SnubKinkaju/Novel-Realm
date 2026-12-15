package com.novelrealm.mobile.core.data.source

import com.sun.net.httpserver.HttpServer
import java.io.Closeable
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Cache
import okhttp3.OkHttpClient

private const val FRESH_TEN_MINUTES = "public, max-age=600"

private const val CACHE_BYTES = 1_000_000L

/**
 * A site on the loopback that lets each of its answers be kept ten minutes, as the site whose empty listing a retry
 * served again: it answers each path with what [answer] gives, and keeps the paths it was asked for. [client] reads it
 * with a cache under [cacheFolder].
 */
class CachingSite(cacheFolder: File) : Closeable {

    @Volatile var answer: (path: String) -> String = { "" }

    private val asked = CopyOnWriteArrayList<String>()

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            val path = exchange.requestURI.path
            val bytes = answer(path).toByteArray()

            asked += path
            exchange.responseHeaders.add("Cache-Control", FRESH_TEN_MINUTES)
            exchange.sendResponseHeaders(200, bytes.size.toLong().takeIf { it > 0 } ?: -1)
            exchange.responseBody.use { it.write(bytes) }
        }

        start()
    }

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}"

    val client: OkHttpClient = OkHttpClient.Builder().cache(Cache(cacheFolder, CACHE_BYTES)).build()

    /** How many times the site was asked for [path], the answers the cache gave in its place left out. */
    fun hits(path: String): Int = asked.count { it == path }

    override fun close() = server.stop(0)
}
