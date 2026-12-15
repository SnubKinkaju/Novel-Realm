// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile

import android.app.ActivityManager
import android.app.Application
import android.content.res.Configuration as DeviceConfiguration
import android.os.LocaleList
import android.provider.Settings
import android.util.Log
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.novelrealm.mobile.app.libraryupdate.LibraryUpdateComponents
import com.novelrealm.mobile.app.libraryupdate.LibraryUpdateComponentsOwner
import com.novelrealm.mobile.app.libraryupdate.LibraryUpdateSources
import com.novelrealm.mobile.app.libraryupdate.LibraryUpdateSync
import com.novelrealm.mobile.app.offline.OfflineComponents
import com.novelrealm.mobile.app.offline.OfflineComponentsOwner
import com.novelrealm.mobile.app.offline.OfflineSources
import com.novelrealm.mobile.app.notify.delivery.PushComponents
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.app.notify.delivery.PushSources
import com.novelrealm.mobile.app.notify.direct.MessageDeliveryWorker
import com.novelrealm.mobile.app.notify.direct.MessageVisibility
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.app.sheetsync.SheetReportWorker
import com.novelrealm.mobile.app.startup.DeferredStart
import com.novelrealm.mobile.app.startup.enableStrictMode
import com.novelrealm.mobile.app.startup.warmTextStack
import com.novelrealm.mobile.core.data.language.AppLocale
import com.novelrealm.mobile.core.data.language.LocalizedContext
import com.novelrealm.mobile.core.data.language.MemberLanguageSync
import com.novelrealm.mobile.core.data.source.siteicon.SiteIconFetcher
import com.novelrealm.mobile.core.data.source.siteicon.SiteIconKeyer
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.date.CalendarDateFormat
import com.novelrealm.mobile.core.ui.image.BrokenImageLog
import com.novelrealm.mobile.core.ui.image.DuplicateImageInterceptor
import com.novelrealm.mobile.core.ui.image.LibraryCoverFetcher
import com.novelrealm.mobile.core.ui.image.LibraryCoverKeyer
import com.novelrealm.mobile.di.AppContainer
import com.novelrealm.mobile.di.AppContainerOwner
import kotlinx.coroutines.launch
import java.io.File
import okio.Path.Companion.toOkioPath

private const val CROSSFADE_MILLIS = 300

private const val IMAGE_LOG_TAG = "Images"

// The single page the library kept before it kept a file per tab.
private const val RETIRED_LIBRARY_SNAPSHOT = "library-snapshot"

// The disk cache of Coil 2, whose entries Coil 3 cannot read: Coil 3 keeps its own, of the same size, in
// coil3_disk_cache.
private const val RETIRED_IMAGE_CACHE = "image_cache"

// The covers of the library, kept apart from Coil's cache of every image as Mihon keeps its library's in its
// CoverCache, with Coil's default size; in the files of the app rather than its cache, which Android may empty.
private const val LIBRARY_COVERS = "library_covers"

// The searches of the server's catalogue, which Explorer no longer has: it searches the sources.
private const val RETIRED_CATALOGUE_QUERIES = "catalogue-queries"

class NovelRealmApp : Application(), AppContainerOwner, PushComponentsOwner, OfflineComponentsOwner,
    LibraryUpdateComponentsOwner, Configuration.Provider, SingletonImageLoader.Factory {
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

    private val sheetSync by lazy {
        SheetReportWorker.Sync(localized, appContainer.sheetReports, appContainer.pendingSheets)
    }

    override val libraryUpdateComponents: LibraryUpdateComponents by lazy {
        with(appContainer) {
            val sources = LibraryUpdateSources(libraryRefreshRepository, libraryUpdateRequests,
                libraryUpdateSettingsStore, download = offlineComponents::downloadChapters) { novelId, ids ->
                novelReadingRepository.mark(novelId, ids, enabled = true, bookmark = false)
            }

            LibraryUpdateComponents(localized, sources, appScope)
        }
    }

    // The manifest removes the default initializer of WorkManager, which would build the workers by reflection: it
    // initializes on demand from here, with the factory that gives them what they need.
    override val workManagerConfiguration: Configuration
        get() {
            val workers = DelegatingWorkerFactory().apply {
                addFactory(pushComponents.workerFactory)
                addFactory(offlineComponents.workerFactory)
                addFactory(sheetSync)
                addFactory(libraryUpdateComponents.workerFactory)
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
        // As Mihon's AndroidSourceManager, built on its own scope: the client of the sites, the index and the sources
        // read their files off the main thread, before the first screen asks for them.
        appContainer.appScope.launch { appContainer.sourceRegistry }
        // The preferences the screens read on the main thread, those of the app and its dates and those of the
        // migrations, loaded off it first so that no screen waits on the disk.
        appContainer.appScope.launch { appContainer.migrationPreferencesStore }
        appContainer.appScope.launch { getSharedPreferences(CalendarDateFormat.STORAGE, MODE_PRIVATE).all }
        appContainer.appScope.launch { deleteSharedPreferences(RETIRED_LIBRARY_SNAPSHOT) }
        appContainer.appScope.launch { deleteSharedPreferences(RETIRED_CATALOGUE_QUERIES) }
        appContainer.appScope.launch { File(cacheDir, RETIRED_IMAGE_CACHE).deleteRecursively() }

        deferredStart = DeferredStart(appContainer.appScope) {
            pushComponents.start()
            offlineComponents.start()
            sheetSync.start(appContainer.appScope)
            libraryUpdateComponents.start()
            appContainer.appScope.launch { appContainer.extensionIndexRepository.refreshWhenDue() }
            appContainer.cardDesignRepository.start(appContainer.sessionStore.isAuthenticated)
            with(appContainer) {
                sessionStore.register(MemberLanguageSync(appScope, appLanguageStore.language) { language ->
                    userRepository.syncLanguage(language)
                })
                val serverChoice: suspend () -> Boolean? = { userRepository.getMe().dataOrNull()?.autoLibraryUpdate }

                sessionStore.register(LibraryUpdateSync(appScope, libraryUpdateSettingsStore, serverChoice) {
                    userRepository.syncAutoLibraryUpdate(it)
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
    // with a second pool of connections to the API. As Mihon's covers, an image of a site goes through the client of
    // its source, so its cookies, Cloudflare and the budget of its host, and an image of the API shares its pool. The
    // cache headers are ignored, Coil 3's default: an image keeps its URL only while it is unchanged (uploads are named
    // after a UUID), so a disk hit draws at once, without asking first. The memory and disk caches keep Coil's default
    // sizes, a fifth of the app's memory class and 2% of the free disk between 10 and 250 MB, as in Coil 2. With the
    // verbose logging of the network settings, on by default in a debug build, each image that failed goes to the log,
    // as Mihon's DebugLogger does; as Mihon's, the setting applies from the next start, the loader being built once.
    // The logos of the sites, as Mihon's extension icons, come from the files of the extensions at hand, never from the
    // network.
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val animatorScale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val covers = lazy { DiskCache.Builder().directory(filesDir.resolve(LIBRARY_COVERS).toOkioPath()).build() }

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { appContainer.imageCalls }))
                add(LibraryCoverKeyer())
                add(LibraryCoverFetcher.Factory(covers))
                add(SiteIconFetcher.Factory { appContainer.extensionIndexRepository.iconBytes(it) })
                add(SiteIconKeyer())
                add(DuplicateImageInterceptor())
            }
            .crossfade((CROSSFADE_MILLIS * animatorScale).toInt())
            .allowRgb565(getSystemService(ActivityManager::class.java).isLowRamDevice)
            .fetcherCoroutineContext(appContainer.network.imageFetches)
            .decoderCoroutineContext(appContainer.network.imageDecodes)
            .apply {
                if (appContainer.networkSettingsStore.settings.value.verboseLogging) {
                    eventListener(BrokenImageLog { Log.w(IMAGE_LOG_TAG, it) })
                }
            }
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
