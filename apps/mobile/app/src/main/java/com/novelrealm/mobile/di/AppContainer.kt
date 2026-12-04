package com.novelrealm.mobile.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.client.api.AuthApi
import com.novelrealm.client.api.CategoryApi
import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.api.ChapterCommentApi
import com.novelrealm.client.api.ChapterCommentFeedbackApi
import com.novelrealm.client.api.ChapterFavoriteApi
import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.api.GenreApi
import com.novelrealm.client.api.GifApi
import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.api.MyCommentsApi
import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.api.PushDeviceApi
import com.novelrealm.client.api.QuoteApi
import com.novelrealm.client.api.ReleaseApi
import com.novelrealm.client.api.ReviewApi
import com.novelrealm.client.api.UserApi
import com.novelrealm.client.api.UserStatsApi
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.activity.MyCommentRepository
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.GifFavoritesStore
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.library.CategoryRepository
import com.novelrealm.mobile.core.data.library.LibraryRepository
import com.novelrealm.mobile.core.data.live.ChapterLiveRepository
import com.novelrealm.mobile.core.data.live.OkHttpChapterLiveApi
import com.novelrealm.mobile.core.data.notification.FirebasePushTokenSource
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.release.ReleaseRepository
import com.novelrealm.mobile.core.data.release.ReleaseStore
import com.novelrealm.mobile.core.data.review.ReviewRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.network.AuthInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.io.File
import java.util.concurrent.TimeUnit

private const val JSON_MEDIA_TYPE = "application/json"
private const val UPDATES_FOLDER = "updates"

/** Above the 25 s between two heartbeats of a live stream, so that only a dead connection times out. */
private const val LIVE_READ_TIMEOUT_SECONDS = 60L

/**
 * The object graph of the app, built lazily by hand: the HTTP client, the APIs, the repositories and the stores.
 * `NovelRealmApp` creates it once; a ViewModel factory reaches it with [appContainer].
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    /** For the writes that must outlive their ViewModel, such as the progress saved when the reader closes. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val tokenStore: TokenStore by lazy { TokenStore(appContext) }

    val sessionStore: SessionStore by lazy {
        SessionStore(tokenStore, onSessionEnded = { preferencesStore.onSessionEnded() })
    }

    val preferencesStore: PreferencesStore by lazy {
        PreferencesStore(
            context = appContext,
            scope = appScope,
            pushToServer = userRepository::updatePreferences,
        )
    }

    val gifFavoritesStore: GifFavoritesStore by lazy { GifFavoritesStore(appContext) }

    private val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }

    // OkHttp allows 5 calls at once to a host by default, and a screen such as the novel page starts eight: the others
    // waited for a free slot, a whole round trip more on the network of a real phone. The whole API sits on one host.
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply { maxRequestsPerHost = maxRequests })
            .addInterceptor(
                AuthInterceptor(
                    readToken = tokenStore::getToken,
                    adoptToken = { token -> tokenStore.saveSession(token, tokenStore.getPseudo()) },
                    onUnauthorized = { sessionStore.onUnauthorized() },
                ),
            )
            .addInterceptor(HttpLoggingInterceptor().apply { level = loggingLevel() })
            .build()
    }

    // The APK of an update comes from GitHub: a client without the authentication interceptor, so that the session
    // token never leaves for another host than the API.
    private val downloadClient: OkHttpClient by lazy { OkHttpClient.Builder().build() }

    // The client of the API without its logging, which would buffer a stream whole, waiting for an end never coming.
    private val liveClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .apply { interceptors().removeAll { it is HttpLoggingInterceptor } }
            .readTimeout(LIVE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
    }

    private val novelApi: NovelApi by lazy { retrofit.create(NovelApi::class.java) }
    private val genreApi: GenreApi by lazy { retrofit.create(GenreApi::class.java) }
    private val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    private val chapterApi: ChapterApi by lazy { retrofit.create(ChapterApi::class.java) }
    private val chapterCommentApi: ChapterCommentApi by lazy { retrofit.create(ChapterCommentApi::class.java) }
    private val chapterCommentFeedbackApi: ChapterCommentFeedbackApi by lazy {
        retrofit.create(ChapterCommentFeedbackApi::class.java)
    }

    private val quoteApi: QuoteApi by lazy { retrofit.create(QuoteApi::class.java) }
    private val passageActivityApi: PassageActivityApi by lazy { retrofit.create(PassageActivityApi::class.java) }
    private val passageCommentApi: PassageCommentApi by lazy { retrofit.create(PassageCommentApi::class.java) }
    private val libraryEntryApi: LibraryEntryApi by lazy { retrofit.create(LibraryEntryApi::class.java) }
    private val chapterProgressApi: ChapterProgressApi by lazy { retrofit.create(ChapterProgressApi::class.java) }
    private val historyApi: HistoryApi by lazy { retrofit.create(HistoryApi::class.java) }
    private val reviewApi: ReviewApi by lazy { retrofit.create(ReviewApi::class.java) }
    private val chapterFavoriteApi: ChapterFavoriteApi by lazy { retrofit.create(ChapterFavoriteApi::class.java) }
    private val categoryApi: CategoryApi by lazy { retrofit.create(CategoryApi::class.java) }
    private val profileApi: ProfileApi by lazy { retrofit.create(ProfileApi::class.java) }
    private val userApi: UserApi by lazy { retrofit.create(UserApi::class.java) }
    private val userStatsApi: UserStatsApi by lazy { retrofit.create(UserStatsApi::class.java) }
    private val notificationApi: NotificationApi by lazy { retrofit.create(NotificationApi::class.java) }
    private val gifApi: GifApi by lazy { retrofit.create(GifApi::class.java) }
    private val myCommentsApi: MyCommentsApi by lazy { retrofit.create(MyCommentsApi::class.java) }
    private val releaseApi: ReleaseApi by lazy { retrofit.create(ReleaseApi::class.java) }
    private val pushDeviceApi: PushDeviceApi by lazy { retrofit.create(PushDeviceApi::class.java) }

    val authRepository: AuthRepository by lazy {
        AuthRepository(authApi, sessionStore, unregisterDevice = pushDeviceRepository::unregister)
    }

    val novelRepository: NovelRepository by lazy { NovelRepository(novelApi, genreApi) }
    val chapterRepository: ChapterRepository by lazy { ChapterRepository(chapterApi) }
    val commentRepository: CommentRepository by lazy {
        CommentRepository(chapterCommentApi, chapterCommentFeedbackApi)
    }

    val quoteRepository: QuoteRepository by lazy { QuoteRepository(quoteApi) }
    val passageRepository: PassageRepository by lazy { PassageRepository(passageActivityApi, passageCommentApi) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(libraryEntryApi) }
    val progressRepository: ProgressRepository by lazy { ProgressRepository(chapterProgressApi) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(historyApi) }
    val reviewRepository: ReviewRepository by lazy { ReviewRepository(reviewApi) }
    val favoriteRepository: FavoriteRepository by lazy { FavoriteRepository(chapterFavoriteApi) }
    val categoryRepository: CategoryRepository by lazy { CategoryRepository(categoryApi) }
    val userRepository: UserRepository by lazy { UserRepository(profileApi, userApi, userStatsApi) }
    val notificationRepository: NotificationRepository by lazy { NotificationRepository(notificationApi) }
    val gifRepository: GifRepository by lazy { GifRepository(gifApi) }
    val myCommentRepository: MyCommentRepository by lazy { MyCommentRepository(myCommentsApi) }

    val chapterLiveRepository: ChapterLiveRepository by lazy {
        ChapterLiveRepository(
            liveApi = OkHttpChapterLiveApi(liveClient, BuildConfig.BASE_URL.toHttpUrl(), Dispatchers.IO),
            scope = appScope,
        )
    }

    // The folder matches the cache-path of res/xml/update_files.xml, which the FileProvider shares with the installer.
    val releaseRepository: ReleaseRepository by lazy {
        ReleaseRepository(
            releaseApi = releaseApi,
            downloadClient = downloadClient,
            downloadDirectory = File(appContext.cacheDir, UPDATES_FOLDER),
            ioDispatcher = Dispatchers.IO,
            installedVersion = BuildConfig.VERSION_NAME,
        )
    }

    val releaseStore: ReleaseStore by lazy { ReleaseStore(appContext) }

    val pushStore: PushStore by lazy { PushStore(appContext) }

    val pushDeviceRepository: PushDeviceRepository by lazy {
        PushDeviceRepository(
            pushDeviceApi = pushDeviceApi,
            tokens = FirebasePushTokenSource(appContext),
            store = pushStore,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }

    private fun loggingLevel(): HttpLoggingInterceptor.Level =
        if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
}

/** What the application implements, so that a ViewModel factory finds the container without importing the app. */
interface AppContainerOwner {
    val appContainer: AppContainer
}

/** The container of the application, from the extras a ViewModel factory receives. */
fun CreationExtras.appContainer(): AppContainer =
    (checkNotNull(this[APPLICATION_KEY]) as AppContainerOwner).appContainer
