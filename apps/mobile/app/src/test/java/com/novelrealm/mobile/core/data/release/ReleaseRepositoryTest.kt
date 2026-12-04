package com.novelrealm.mobile.core.data.release

import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.ServerStub
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val APK_URL = "https://github.com/o/r/releases/download/v1.4.0/novel-realm-1.4.0.apk"
private const val NOT_FOUND = 404

class ReleaseRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun theApkIsWrittenUnderItsVersionAndReplacesAnEarlierDownload() = runTest {
        val directory = folder.newFolder("updates")
        directory.resolve("novel-realm-1.3.0.apk").writeText("old")

        val progress = mutableListOf<Float>()

        val result = repository(ServerStub("apk bytes"), directory).downloadApk(APK_URL, "1.4.0") { progress += it }

        val apk = (result as ApiResult.Success).data
        assertEquals("apk bytes", apk.readText())
        assertEquals(listOf("novel-realm-1.4.0.apk"), directory.list()?.toList())
        assertEquals(1f, progress.last())
    }

    @Test
    fun aFailedDownloadAnswersItsStatusAndLeavesNoFile() = runTest {
        val directory = folder.newFolder("updates")

        val result = repository(NotFound(), directory).downloadApk(APK_URL, "1.4.0") {}

        assertEquals(NOT_FOUND, (result as ApiResult.Error).code)
        assertEquals(emptyList<String>(), directory.list()?.toList())
    }

    private fun TestScope.repository(server: Interceptor, directory: java.io.File) = ReleaseRepository(
        releaseApi = FakeReleaseApi(),
        downloadClient = OkHttpClient.Builder().addInterceptor(server).build(),
        downloadDirectory = directory,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        installedVersion = "1.3.0",
    )
}

/** Answers every request with a 404, as GitHub does for an asset that does not exist. */
private class NotFound : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response = Response.Builder()
        .request(chain.request())
        .protocol(Protocol.HTTP_1_1)
        .code(NOT_FOUND)
        .message("Not Found")
        .body("".toResponseBody())
        .build()
}
