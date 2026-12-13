// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile

import android.app.ActivityManager
import android.app.Application
import android.content.res.Configuration as DeviceConfiguration
import android.os.LocaleList
import android.provider.Settings
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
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
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.app.startup.DeferredStart
import com.novelrealm.mobile.app.startup.enableStrictMode
import com.novelrealm.mobile.app.startup.warmTextStack
import com.novelrealm.mobile.core.data.language.AppLocale
import com.novelrealm.mobile.core.data.language.LocalizedContext
import com.novelrealm.mobile.core.data.language.MemberLanguageSync
import com.novelrealm.mobile.core.ui.image.DuplicateImageInterceptor
import com.novelrealm.mobile.di.AppContainer
import com.novelrealm.mobile.di.AppContainerOwner
import kotlinx.coroutines.launch
import java.io.File

private const val CROSSFADE_MILLIS = 300

// The single page the library kept before it kept a file per tab.
private const val RETIRED_LIBRARY_SNAPSHOT = "library-snapshot"

// The disk cache of Coil 2, whose entries Coil 3 cannot read: Coil 3 keeps its own, of the same size, in
// coil3_disk_cache.
private const val RETIRED_IMAGE_CACHE = "image_cache"

class NovelRealmApp : Application(), AppContainerOwner, PushComponentsOwner, OfflineComponentsOwner,
    Configuration.Provider, SingletonImageLoader.Factory {
    override lateinit var appContainer: AppContainer
        private set

    private val visibility = MessageVisibility()
    private val localized by lazy { LocalizedContext(this) }
    private var locales: LocaleList? = null
    private lateinit var deferredStart: DeferredStart

    override val pushComponents: PushComponents by lazy {
        with(appContainer) {
            PushComponents(
                context = localized,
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

            OfflineComponents(localized, sources, appScope)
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
        enableStrictMode()
        super.onCreate()
        AppLocale.applyDefault(this)
        initializeFirebase()
        appContainer = AppContainer(this)
        appContainer.appScope.launch { warmTextStack() }
        registerActivityLifecycleCallbacks(visibility)
        appContainer.appScope.launch { appContainer.sessionStore.restore() }
        // As Mihon's PreferencesPreload: the library's last pages are read while the activity starts, not after it.
        appContainer.librarySnapshotStore.preload(appContainer.appScope)
        appContainer.appScope.launch { deleteSharedPreferences(RETIRED_LIBRARY_SNAPSHOT) }
        appContainer.appScope.launch { File(cacheDir, RETIRED_IMAGE_CACHE).deleteRecursively() }

        deferredStart = DeferredStart(appContainer.appScope) {
            pushComponents.start()
            offlineComponents.start()
            appContainer.cardDesignRepository.start(appContainer.sessionStore.isAuthenticated)
            with(appContainer) {
                sessionStore.register(MemberLanguageSync(appScope, appLanguageStore.language) { language ->
                    userRepository.syncLanguage(language)
                })
            }
        }

        deferredStart.launch()
    }

    // Android keeps the name a channel was created with: a change of language, in the app or in the settings of
    // Android, names the channels again. Their ids, which the server reads, never change.
    override fun onConfigurationChanged(newConfig: DeviceConfiguration) {
        super.onConfigurationChanged(newConfig)
        AppLocale.applyDefault(this)

        if (newConfig.locales == locales) return

        locales = newConfig.locales
        appContainer.appLanguageStore.refresh()
        createPushChannels(localized)
    }

    /** The activity drew its first frame: the push and the downloads may start. */
    fun onFirstFrame() = deferredStart.onFirstFrame()

    /** Back in the app, perhaps from the settings of Android: the server learns what changed. */
    fun onAppVisible() = deferredStart.afterStart { pushComponents.onAppVisible() }

    // As Mihon's App.newImageLoader: Coil would otherwise start a thread per image, and an OkHttp client of its own
    // with a second pool of connections to the API. The cache headers are ignored, Coil 3's default: an image keeps its
    // URL only while it is unchanged (uploads are named after a UUID), so a disk hit draws at once, without asking
    // first. The memory and disk caches keep Coil's default sizes, a fifth of the app's memory class and 2% of the free
    // disk between 10 and 250 MB, the same in Coil 2 and Coil 3.
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val animatorScale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { appContainer.network.downloadClient }))
                add(DuplicateImageInterceptor())
            }
            .crossfade((CROSSFADE_MILLIS * animatorScale).toInt())
            .allowRgb565(getSystemService(ActivityManager::class.java).isLowRamDevice)
            .fetcherCoroutineContext(appContainer.network.imageFetches)
            .decoderCoroutineContext(appContainer.network.imageDecodes)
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
