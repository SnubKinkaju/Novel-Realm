package com.novelrealm.mobile.testing

import android.app.Application
import androidx.core.graphics.drawable.toDrawable
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult

private const val PICTURE = 0xFF8D9AA6.toInt()

/**
 * The application of the screenshot tests, in place of NovelRealmApp, which would start Firebase, the container and
 * its stores. Every image, a cover, an avatar or a GIF, draws as one flat grey at once, so that no image waits on the
 * network or on a thread and every screenshot shows the same pixels.
 */
class ScreenshotApplication : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(FlatPicture) }
        .build()

    private object FlatPicture : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
            SuccessResult(PICTURE.toDrawable().asImage(), chain.request, DataSource.MEMORY)
    }
}
