package com.novelrealm.mobile.di

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.data.local.GifFavoritesStore
import com.novelrealm.mobile.data.local.PreferencesStore
import com.novelrealm.mobile.data.local.SessionStore
import com.novelrealm.mobile.data.local.TokenStorage
import com.novelrealm.mobile.data.remote.api.account.AuthApi
import com.novelrealm.mobile.data.remote.api.account.UserApi
import com.novelrealm.mobile.data.remote.api.catalog.CategoryApi
import com.novelrealm.mobile.data.remote.api.catalog.ChapterApi
import com.novelrealm.mobile.data.remote.api.catalog.NovelApi
import com.novelrealm.mobile.data.remote.api.discussion.CommentApi
import com.novelrealm.mobile.data.remote.api.discussion.GifApi
import com.novelrealm.mobile.data.remote.api.discussion.NotificationApi
import com.novelrealm.mobile.data.remote.api.discussion.ReviewApi
import com.novelrealm.mobile.data.remote.api.library.FavoriteApi
import com.novelrealm.mobile.data.remote.api.library.HistoryApi
import com.novelrealm.mobile.data.remote.api.library.LibraryApi
import com.novelrealm.mobile.data.remote.api.library.ProgressApi
import com.novelrealm.mobile.data.remote.api.passage.PassageApi
import com.novelrealm.mobile.data.remote.api.passage.QuoteApi
import com.novelrealm.mobile.data.remote.http.AuthInterceptor
import com.novelrealm.mobile.data.repository.account.AuthRepository
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.catalog.CategoryRepository
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.catalog.NovelRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.data.repository.discussion.NotificationRepository
import com.novelrealm.mobile.data.repository.discussion.ReviewRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.HistoryRepository
import com.novelrealm.mobile.data.repository.library.LibraryRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import com.novelrealm.mobile.data.repository.passage.QuoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

private const val JSON_MEDIA_TYPE = "application/json"

/**
 * The object graph of the app, built lazily by hand: the Gradle plugin of Hilt does not support AGP 9. [init] receives
 * the application context once, from `NovelRealmApp`, before anything reads the graph.
 */
object ServiceLocator {

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** For the writes that must outlive their ViewModel, such as the progress saved when the reader closes. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val tokenStorage: TokenStorage by lazy { TokenStorage(appContext) }

    val sessionStore: SessionStore by lazy {
        SessionStore(tokenStorage, onSessionEnded = { preferencesStore.onSessionEnded() })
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
            .addInterceptor(AuthInterceptor(tokenStorage, onUnauthorized = { sessionStore.onUnauthorized() }))
            .addInterceptor(HttpLoggingInterceptor().apply { level = loggingLevel() })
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
    private val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    private val chapterApi: ChapterApi by lazy { retrofit.create(ChapterApi::class.java) }
    private val commentApi: CommentApi by lazy { retrofit.create(CommentApi::class.java) }
    private val quoteApi: QuoteApi by lazy { retrofit.create(QuoteApi::class.java) }
    private val passageApi: PassageApi by lazy { retrofit.create(PassageApi::class.java) }
    private val libraryApi: LibraryApi by lazy { retrofit.create(LibraryApi::class.java) }
    private val progressApi: ProgressApi by lazy { retrofit.create(ProgressApi::class.java) }
    private val historyApi: HistoryApi by lazy { retrofit.create(HistoryApi::class.java) }
    private val reviewApi: ReviewApi by lazy { retrofit.create(ReviewApi::class.java) }
    private val favoriteApi: FavoriteApi by lazy { retrofit.create(FavoriteApi::class.java) }
    private val categoryApi: CategoryApi by lazy { retrofit.create(CategoryApi::class.java) }
    private val userApi: UserApi by lazy { retrofit.create(UserApi::class.java) }
    private val notificationApi: NotificationApi by lazy { retrofit.create(NotificationApi::class.java) }
    private val gifApi: GifApi by lazy { retrofit.create(GifApi::class.java) }

    val authRepository: AuthRepository by lazy { AuthRepository(authApi, sessionStore) }
    val novelRepository: NovelRepository by lazy { NovelRepository(novelApi) }
    val chapterRepository: ChapterRepository by lazy { ChapterRepository(chapterApi) }
    val commentRepository: CommentRepository by lazy { CommentRepository(commentApi) }
    val quoteRepository: QuoteRepository by lazy { QuoteRepository(quoteApi) }
    val passageRepository: PassageRepository by lazy { PassageRepository(passageApi) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(libraryApi) }
    val progressRepository: ProgressRepository by lazy { ProgressRepository(progressApi) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(historyApi) }
    val reviewRepository: ReviewRepository by lazy { ReviewRepository(reviewApi) }
    val favoriteRepository: FavoriteRepository by lazy { FavoriteRepository(favoriteApi) }
    val categoryRepository: CategoryRepository by lazy { CategoryRepository(categoryApi) }
    val userRepository: UserRepository by lazy { UserRepository(userApi) }
    val notificationRepository: NotificationRepository by lazy { NotificationRepository(notificationApi) }
    val gifRepository: GifRepository by lazy { GifRepository(gifApi) }

    private fun loggingLevel(): HttpLoggingInterceptor.Level =
        if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
}
