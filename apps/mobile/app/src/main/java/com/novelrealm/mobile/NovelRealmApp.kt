// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile

import android.app.ActivityManager
import android.app.Application
import android.provider.Settings
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.novelrealm.mobile.app.offline.OfflineComponents
import com.novelrealm.mobile.app.offline.OfflineComponentsOwner
import com.novelrealm.mobile.app.offline.OfflineSources
import com.novelrealm.mobile.app.notify.delivery.PushComponents
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.app.notify.delivery.PushSources
import com.novelrealm.mobile.app.notify.direct.MessageDeliveryWorker
import com.novelrealm.mobile.app.notify.direct.MessageVisibility
import com.novelrealm.mobile.app.startup.DeferredStart
import com.novelrealm.mobile.app.startup.warmTextStack
import com.novelrealm.mobile.core.ui.image.DuplicateImageInterceptor
import com.novelrealm.mobile.di.AppContainer
import com.novelrealm.mobile.di.AppContainerOwner
import kotlinx.coroutines.launch

private const val CROSSFADE_MILLIS = 300

// The single page the library kept before it kept a file per tab.
private const val RETIRED_LIBRARY_SNAPSHOT = "library-snapshot"

class NovelRealmApp : Application(), AppContainerOwner, PushComponentsOwner, OfflineComponentsOwner,
    Configuration.Provider, ImageLoaderFactory {
    override lateinit var appContainer: AppContainer
        private set

    private val visibility = MessageVisibility()
    private lateinit var deferredStart: DeferredStart

    override val pushComponents: PushComponents by lazy {
        with(appContainer) {
            PushComponents(
                context = this@NovelRealmApp,
                sources = PushSources(sessionStore, notificationRepository, pushStore, pushDeviceRepository),
                scope = appScope,
                foreground = { visibility.foreground },
                onNewChapters = { novelId, count -> offlineComponents.downloadNewChapters(novelId, count) },
            )
        }
    }

    override val offlineComponents: OfflineComponents by lazy {
        with(appContainer) {
            val sources = OfflineSources(downloadRepository, downloadSettingsStore, progressRepository,
                pendingProgressStore, novelRepository, chapterRepository)

            OfflineComponents(this@NovelRealmApp, sources, appScope)
        }
    }

    // The manifest removes the default initializer of WorkManager, which would build the workers by reflection: it
    // initializes on demand from here, with the factory that gives them what they need.
    override val workManagerConfiguration: Configuration
        get() {
            val workers = DelegatingWorkerFactory().apply {
                addFactory(pushComponents.workerFactory)
                addFactory(offlineComponents.workerFactory)
                addFactory(MessageDeliveryWorker.Factory(
                    appContainer.sessionStore, appContainer.conversationRepository,
                ))
            }

            return Configuration.Builder().setWorkerFactory(workers).build()
        }

    override fun onCreate() {
        super.onCreate()
        initializeFirebase()
        appContainer = AppContainer(this)
        appContainer.appScope.launch { warmTextStack() }
        registerActivityLifecycleCallbacks(visibility)
        appContainer.appScope.launch { appContainer.sessionStore.restore() }
        // As Mihon's PreferencesPreload: the library's last pages are read while the activity starts, not after it.
        appContainer.librarySnapshotStore.preload(appContainer.appScope)
        appContainer.appScope.launch { deleteSharedPreferences(RETIRED_LIBRARY_SNAPSHOT) }

        deferredStart = DeferredStart(appContainer.appScope) {
            pushComponents.start()
            offlineComponents.start()
            appContainer.cardDesignRepository.start(appContainer.sessionStore.isAuthenticated)
        }

        deferredStart.launch()
    }

    /** The activity drew its first frame: the push and the downloads may start. */
    fun onFirstFrame() = deferredStart.onFirstFrame()

    /** Back in the app, perhaps from the settings of Android: the server learns what changed. */
    fun onAppVisible() = deferredStart.afterStart { pushComponents.onAppVisible() }

    // As Mihon's App.newImageLoader: Coil would otherwise start a thread per image, and an OkHttp client of its own
    // with a second pool of connections to the API. The cache headers are ignored, as Coil 3 does: an image keeps its
    // URL only while it is unchanged (uploads are named after a UUID), so a disk hit draws at once, without asking
    // first.
    override fun newImageLoader(): ImageLoader {
        val animatorScale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        return ImageLoader.Builder(this)
            .okHttpClient { appContainer.network.downloadClient }
            .respectCacheHeaders(false)
            .components { add(DuplicateImageInterceptor()) }
            .crossfade((CROSSFADE_MILLIS * animatorScale).toInt())
            .allowRgb565(getSystemService(ActivityManager::class.java).isLowRamDevice)
            .fetcherDispatcher(appContainer.network.imageFetches)
            .decoderDispatcher(appContainer.network.imageDecodes)
            .build()
    }

    /**
     * Firebase from the values of BuildConfig, as the google-services plugin would from its JSON file, which the app
     * does without; the manifest removes the provider that would try first. A build with a blank value has no push.
     */
    private fun initializeFirebase() {
        val values = listOf(
            BuildConfig.FIREBASE_PROJECT_ID,
            BuildConfig.FIREBASE_APPLICATION_ID,
            BuildConfig.FIREBASE_API_KEY,
            BuildConfig.FIREBASE_SENDER_ID,
        )

        if (values.any { it.isBlank() } || FirebaseApp.getApps(this).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setApplicationId(BuildConfig.FIREBASE_APPLICATION_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
            .build()

        FirebaseApp.initializeApp(this, options)
    }
}
