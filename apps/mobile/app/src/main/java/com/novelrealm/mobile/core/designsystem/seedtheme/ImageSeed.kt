package com.novelrealm.mobile.core.designsystem.seedtheme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.novelrealm.mobile.core.designsystem.tonal.seedOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SAMPLE_SIZE = 48
private const val CACHED_PICTURES = 32

/** Shared by every page: a banner sampled for the profile is not sampled again for the theme of the app. */
private val imageSeeds = SeedCache(CACHED_PICTURES)

/**
 * The seed colour of the picture at [url], null while it loads, without one, or too grey to give one. The picture is
 * sampled once, small, off the main thread; a page that comes back finds the seed at once, without a frame of delay.
 */
@Composable
fun rememberImageSeed(url: String?): Int? {
    val context = LocalContext.current.applicationContext
    val seed = remember(url) { mutableStateOf(url?.let(imageSeeds::peek)) }

    LaunchedEffect(url) {
        if (url != null && seed.value == null) seed.value = imageSeeds.get(url) { sample(context, url) }
    }

    return seed.value?.color
}

/**
 * Gives the samples the seed of the picture at [url] kept from an earlier launch, so that a page showing it in its
 * colours draws them from its first frame rather than a frame recoloured once the picture is sampled again.
 */
fun knowImageSeed(url: String, color: Int) = imageSeeds.put(url, SampledSeed(color))

private suspend fun sample(context: Context, url: String,
    dispatcher: CoroutineDispatcher = Dispatchers.Default): Result<Int?> {
    val request = ImageRequest.Builder(context).data(url).size(SAMPLE_SIZE).allowHardware(false).build()
    val result = context.imageLoader.execute(request) as? SuccessResult
        ?: return Result.failure(IllegalStateException("The picture did not load"))

    return withContext(dispatcher) {
        val bitmap = result.image.toBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)

        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        Result.success(seedOf(pixels))
    }
}
