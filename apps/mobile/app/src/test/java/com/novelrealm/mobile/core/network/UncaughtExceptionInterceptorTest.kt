package com.novelrealm.mobile.core.network

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private val Unreached = Request.Builder().url("http://127.0.0.1:9/api/novels/1").build()

class UncaughtExceptionInterceptorTest {

    private fun client(failure: Throwable, executor: ExecutorService? = null) = OkHttpClient.Builder()
        .apply { executor?.let { dispatcher(Dispatcher(it)) } }
        .addInterceptor(UncaughtExceptionInterceptor())
        .addInterceptor(Interceptor { throw failure })
        .build()

    @Test
    fun anExceptionFurtherDownTheChainLeavesAsAnIOException() {
        val failure = IllegalStateException("The Keystore is locked")

        val thrown = assertThrows(IOException::class.java) { client(failure).newCall(Unreached).execute() }

        assertEquals(failure, thrown.cause)
    }

    /** Without the interceptor OkHttp rethrows it on its own thread, which kills the process of an Android app. */
    @Test
    fun anAsynchronousCallReportsTheFailureAndLeavesItsThreadAlive() {
        val uncaught = mutableListOf<Throwable>()
        val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task).apply {
                setUncaughtExceptionHandler { _, error -> synchronized(uncaught) { uncaught += error } }
            }
        }

        val failed = CountDownLatch(1)
        var reported: IOException? = null

        client(IllegalStateException("The session callback failed"), executor).newCall(Unreached).enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    reported = e
                    failed.countDown()
                }

                override fun onResponse(call: Call, response: Response) = response.close()
            },
        )

        assertTrue(failed.await(5, TimeUnit.SECONDS))
        executor.shutdown()
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        assertTrue(reported?.cause is IllegalStateException)
        assertEquals(emptyList<Throwable>(), synchronized(uncaught) { uncaught.toList() })
    }

    @Test
    fun anErrorOfTheVirtualMachineLeavesAsItCame() {
        val failure = AssertionError("The heap is exhausted")

        val thrown = assertThrows(AssertionError::class.java) { client(failure).newCall(Unreached).execute() }

        assertEquals(failure, thrown)
    }
}
