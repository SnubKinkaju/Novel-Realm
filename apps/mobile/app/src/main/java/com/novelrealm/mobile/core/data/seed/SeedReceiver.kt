package com.novelrealm.mobile.core.data.seed

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "Seed"
private const val ACTION_GENERATE = "com.novelrealm.mobile.seed.GENERATE"
private const val DEFAULT_NOVELS = 300
private const val DEFAULT_CHAPTERS = 1_000

/**
 * Fills the database of the profile open on a debug or benchmark build, from adb, while the app is open:
 * `adb shell am broadcast -a com.novelrealm.mobile.seed.GENERATE -p <application id> --ei novels 300 --ei chapters
 * 1000` makes up a library of that size. The app registers it when it starts, on those builds only, and only the
 * shell, which holds DUMP, may send it. The broadcast completes once the library is written, its result data the
 * number of novels written; the log tag `Seed` says it too.
 */
class SeedReceiver(private val scope: CoroutineScope, private val library: () -> SyntheticLibrary) :
    BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val size = SeedSize(
            novels = intent.getIntExtra("novels", DEFAULT_NOVELS),
            chapters = intent.getIntExtra("chapters", DEFAULT_CHAPTERS),
        )

        scope.launch {
            runCatching { library().run(size) }
                .onSuccess { pending.resultData = it.toString() }
                .onFailure { Log.e(TAG, "Seeding failed", it) }

            pending.finish()
        }
    }

    companion object {
        /** Listens for the seed for as long as the app runs. */
        fun register(context: Context, scope: CoroutineScope, library: () -> SyntheticLibrary) {
            ContextCompat.registerReceiver(context, SeedReceiver(scope, library), IntentFilter(ACTION_GENERATE),
                Manifest.permission.DUMP, null, ContextCompat.RECEIVER_EXPORTED)
        }

        /** What the library generator writes to the log. */
        fun log(message: String) {
            Log.i(TAG, message)
        }
    }
}
