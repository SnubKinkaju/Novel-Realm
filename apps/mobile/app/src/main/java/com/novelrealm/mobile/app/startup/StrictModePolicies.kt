package com.novelrealm.mobile.app.startup

import android.os.StrictMode
import com.novelrealm.mobile.BuildConfig

/**
 * StrictMode for a debug build: disk and network work on the main thread, a closable never closed, and plain http when
 * the build talks to an https server, each logged under the StrictMode tag and never fatal. A debug build against the
 * local stack speaks http by design, so the cleartext check would report every request there. A release build skips
 * this, and R8 drops it.
 */
fun enableStrictMode() {
    if (!BuildConfig.DEBUG) return

    StrictMode.setThreadPolicy(
        StrictMode.ThreadPolicy.Builder()
            .detectDiskReads()
            .detectDiskWrites()
            .detectNetwork()
            .penaltyLog()
            .build(),
    )

    val vmPolicy = StrictMode.VmPolicy.Builder()
        .detectLeakedClosableObjects()
        .penaltyLog()

    if (BuildConfig.BASE_URL.startsWith("https://")) vmPolicy.detectCleartextNetwork()

    StrictMode.setVmPolicy(vmPolicy.build())
}
