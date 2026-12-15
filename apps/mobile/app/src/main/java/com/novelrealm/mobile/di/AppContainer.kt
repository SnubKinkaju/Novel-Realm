package com.novelrealm.mobile.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.novelrealm.client.api.AnnotationAnchorApi
import com.novelrealm.client.api.AuthApi
import com.novelrealm.client.api.CategoryApi
import com.novelrealm.client.api.ChapterApi
import com.novelrealm.client.api.ChapterCommentApi
import com.novelrealm.client.api.ChapterCommentFeedbackApi
import com.novelrealm.client.api.ChapterFavoriteApi
import com.novelrealm.client.api.ChapterLiveApi as ChapterLiveRemoteApi
import com.novelrealm.client.api.ChapterMentionApi
import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.api.DirectConversationApi
import com.novelrealm.client.api.DirectMessageApi
import com.novelrealm.client.api.GifApi
import com.novelrealm.client.api.GifFavoriteApi
import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.api.MessagingCandidateApi
import com.novelrealm.client.api.UpdatesApi
import com.novelrealm.client.api.LibraryBatchApi
import com.novelrealm.client.api.LibraryBrowseApi
import com.novelrealm.client.api.LibraryEditionApi
import com.novelrealm.client.api.LibraryEntryApi
import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.api.LibraryMarkApi
import com.novelrealm.client.api.LibraryNewsApi
import com.novelrealm.client.api.MemberCommentsApi
import com.novelrealm.client.api.MemberFollowApi
import com.novelrealm.client.api.MemberProfileApi
import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.MemberSuggestionApi
import com.novelrealm.client.api.MemberStatsApi
import com.novelrealm.client.api.MessageReportApi
import com.novelrealm.client.api.MessagingSettingsApi
import com.novelrealm.client.api.MessagingStreamApi
import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.api.NovelReadingApi
import com.novelrealm.client.api.PassageActivityApi
import com.novelrealm.client.api.PassageCommentApi
import com.novelrealm.client.api.PassageMentionApi
import com.novelrealm.client.api.ProfileApi
import com.novelrealm.client.api.PushDeviceApi
import com.novelrealm.client.api.QuoteApi
import com.novelrealm.client.api.QuoteCardApi
import com.novelrealm.client.api.ReactionFrequencyApi
import com.novelrealm.client.api.ReleaseApi
import com.novelrealm.client.api.ReviewApi
import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.api.ShelfOrderApi
import com.novelrealm.client.api.ShelfPreferenceApi
import com.novelrealm.client.api.SocialFeedApi
import com.novelrealm.client.api.SocialInboxApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.data.account.AuthRepository
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.carddesign.CardDesignRepository
import com.novelrealm.mobile.core.data.carddesign.StoredCards
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.chaptertext.ServerChapterText
import com.novelrealm.mobile.core.data.language.AppLanguageStore
import com.novelrealm.mobile.core.data.migration.move.EditionMoveRepository
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.readersearch.RecentReaderStore
import com.novelrealm.mobile.core.data.catalog.SearchRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.DiscussionUpdatesRepository
import com.novelrealm.mobile.core.data.discussion.GifFavoritesRepository
import com.novelrealm.mobile.core.data.discussion.GifFavoritesStore
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.emoji.EmojiCatalogStore
import com.novelrealm.mobile.core.data.emoji.ReactionFrequencyStore
import com.novelrealm.mobile.core.data.emoji.ReactionPaletteRepository
import com.novelrealm.mobile.core.data.inbox.InboxRepository
import com.novelrealm.mobile.core.data.inbox.InboxUnreadRepository
import com.novelrealm.mobile.core.data.inbox.InboxUnreadStore
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshotStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.live.ChapterLiveRepository
import com.novelrealm.mobile.core.data.live.FollowedChapterLiveApi
import com.novelrealm.mobile.core.data.live.LiveStreamTap
import com.novelrealm.mobile.core.data.live.OkHttpChapterLiveApi
import com.novelrealm.mobile.core.data.messagecache.MessagingCacheStore
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.data.messages.MessagingSettingsRepository
import com.novelrealm.mobile.core.data.messages.messagingStream
import com.novelrealm.mobile.core.data.notification.FirebasePushTokenSource
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.preferences.OwnAvatarStore
import com.novelrealm.mobile.core.data.preferences.OwnBannerStore
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.profile.ProfileContentRepository
import com.novelrealm.mobile.core.data.publication.SocialFeedRepository
import com.novelrealm.mobile.core.data.quotecard.CardMediaRepository
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.data.updates.UpdatesRepository
import com.novelrealm.mobile.core.data.updates.UpdatesSnapshotStore
import com.novelrealm.mobile.core.data.release.ReleaseRepository
import com.novelrealm.mobile.core.data.release.ReleaseStore
import com.novelrealm.mobile.core.data.review.ReviewRepository
import com.novelrealm.mobile.core.data.session.InstallationStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.core.data.sheetreport.ServerNovelPage
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseRepository
import com.novelrealm.mobile.core.data.sheetreport.SheetShelving
import com.novelrealm.mobile.core.network.safeApiCall
import com.novelrealm.mobile.core.ui.readertext.ReaderTextWarmup
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.create

/**
 * The object graph of the app, built lazily by hand: the HTTP client, the APIs, the repositories and the stores.
 * `NovelRealmApp` creates it once; a ViewModel factory reaches it with [appContainer].
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    /** For the writes that must outlive their ViewModel, such as the progress saved when the reader closes. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val cardMediaRepository by lazy { CardMediaRepository(appContext, Dispatchers.IO) }

    private val tokenStore: TokenStore by lazy { TokenStore(appContext) }

    // Each holder of what belongs to the account registers as the container builds it: see SessionScoped.
    val sessionStore: SessionStore by lazy { SessionStore(tokenStore) }

    val preferencesStore: PreferencesStore by lazy {
        PreferencesStore(
            context = appContext,
            scope = appScope,
            users = userRepository,
            session = sessionStore,
        ).also(sessionStore::register)
    }

    val conversationRepository by lazy {
        val cache = MessagingCacheStore(File(appContext.filesDir, "messaging"), sessionStore::userId, network.json,
            Dispatchers.IO)
        ConversationRepository(retrofit.create(DirectConversationApi::class.java), cache)
    }

    val messageRepository by lazy {
        MessageRepository(retrofit.create(DirectMessageApi::class.java), retrofit.create(MessageReportApi::class.java))
    }

    val messageDirectoryRepository by lazy {
        MessageDirectoryRepository(retrofit.create(MessagingCandidateApi::class.java),
            retrofit.create(MemberFollowApi::class.java),
            retrofit.create(MemberSafetyApi::class.java),
            profileApi, sessionStore, memberRepository)
    }

    val messagingSettingsRepository by lazy {
        MessagingSettingsRepository(retrofit.create(MessagingSettingsApi::class.java))
    }

    private val installation by lazy { InstallationStore(appContext) }

    // The one stream of the app: the discussions of the chapters open in the reader ride on it.
    private val liveStreamTap = LiveStreamTap()

    val messagingLiveRepository by lazy {
        val stream = OkHttpChapterLiveApi(network.liveClient, BuildConfig.BASE_URL.toHttpUrl(), Dispatchers.IO)
        MessagingLiveRepository(retrofit.create(MessagingStreamApi::class.java),
            liveStreamTap.watch(stream.messagingStream(installation)), network.json, appScope,
            signedIn = sessionStore.isAuthenticated)
    }

    // A session opened before the app kept the member's id names the member by pseudo until the next sign-in.
    val gifFavoritesRepository by lazy {
        val member = { sessionStore.userId()?.let { "id/$it" } ?: sessionStore.pseudo.value?.let { "pseudo/$it" } }
        val store = GifFavoritesStore(appContext, member())

        GifFavoritesRepository(retrofit.create(GifFavoriteApi::class.java), store, member)
    }

    val catalogDisplayStore by lazy { CatalogDisplayStore(appContext) }
    val chapterGestureStore by lazy { ChapterGestureStore(appContext) }

    fun recentReaderStore() = RecentReaderStore(appContext, sessionStore)

    val libraryDisplayStore: LibraryDisplayStore by lazy { LibraryDisplayStore(appContext) }

    // Built on the main thread at launch, to preload: the folder and the account are read later, on IO.
    val librarySnapshotStore: LibrarySnapshotStore by lazy {
        LibrarySnapshotStore({ File(appContext.noBackupFilesDir, "library") }, { sessionStore.userId() })
    }

    internal val network by lazy { AppNetwork(tokenStore, sessionStore, appContext.cacheDir) }
    private val offline by lazy { OfflineGraph(appContext, network, appScope, sessionStore) { chapterTexts } }
    val downloadRepository get() = offline.downloadRepository
    val downloadSettingsStore get() = offline.settingsStore
    val pendingProgressStore get() = offline.pendingProgressStore
    val historyChanges get() = offline.historyChanges
    private val retrofit get() = network.retrofit

    // The sites are reached apart from the API: their client never carries the member's token or the API's cookies.
    // The index of the extensions and the sources read the sites with it alone.
    private val extensions by lazy {
        ExtensionsGraph(appContext, appScope, { retrofit.create(SheetApi::class.java) }, sessionStore)
    }

    val siteNetwork get() = extensions.network

    /** The calls of the images: those of the API share its connections, those of a site go through its source. */
    val imageCalls: Call.Factory by lazy { extensions.imageCalls(network.downloadClient) }
    val networkSettingsStore get() = extensions.settingsStore
    val siteBrowsingStore get() = extensions.browsingStore
    val sourcePreferencesStore get() = extensions.sourcePreferencesStore
    val extensionIndexRepository get() = extensions.indexRepository
    val sourceRegistry get() = extensions.sourceRegistry
    val sourceListRepository get() = extensions.sourceListRepository
    val extensionListRepository get() = extensions.extensionListRepository
    val sourceBrowseRepository get() = extensions.sourceBrowseRepository
    val globalSearchRepository get() = extensions.globalSearchRepository
    val sourceNovelRepository get() = extensions.sourceNovelRepository
    val sheetReports get() = extensions.sheetReports
    val pendingSheets get() = extensions.pendingSheets
    val sheetLookup get() = extensions.sheetLookup
    val sheetFirstUse by lazy {
        SheetFirstUseRepository(sheetReports, sheetLookup,
            ServerNovelPage(novelRepository, chapterRepository, chapterActivityRepository), novelReadingRepository,
            SheetShelving(libraryRepository, shelfFilingRepository))
    }

    val migrationPreferencesStore get() = extensions.migrationPreferencesStore
    val migrationPickStore get() = extensions.migrationPickStore
    val candidateRepository get() = extensions.candidateRepository

    private val novelApi: NovelApi by lazy { retrofit.create(NovelApi::class.java) }
    private val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    private val passageActivityApi: PassageActivityApi by lazy { retrofit.create(PassageActivityApi::class.java) }
    private val passageCommentApi: PassageCommentApi by lazy { retrofit.create(PassageCommentApi::class.java) }
    private val profileApi: ProfileApi by lazy { retrofit.create(ProfileApi::class.java) }
    private val notificationApi: NotificationApi by lazy { retrofit.create(NotificationApi::class.java) }
    private val socialInbox by lazy { retrofit.create(SocialInboxApi::class.java) }

    val authRepository: AuthRepository by lazy {
        AuthRepository(authApi, sessionStore, preferencesStore, unregisterDevice = pushDeviceRepository::unregister)
    }

    val searchRepository by lazy { SearchRepository(novelRepository) }

    val novelRepository: NovelRepository by lazy {
        NovelRepository(novelApi, offline.shelf) { novel -> extensions.novelSites.of(novel) }
    }

    private val chapterApi: ChapterApi by lazy { retrofit.create(ChapterApi::class.java) }

    // The reader and the downloads read a chapter from the site of its edition, the server's text as the fallback.
    private val chapterTexts by lazy {
        extensions.chapterTexts(ServerChapterText(chapterApi)) { novelRepository.cardBook(it)?.editions.orEmpty() }
    }

    val chapterRepository by lazy {
        val preparation = ReaderChapterPreparation({ passageRepository }, { anchorRepository },
            ReaderTextWarmup(appContext, Dispatchers.Default), preferencesStore)

        val siteSync = extensions.siteChapterSync(novelRepository::cardBook)

        ChapterRepository(chapterApi, offline.shelf, preparation, chapterTexts, siteSync::sync)
    }

    val commentRepository: CommentRepository by lazy {
        CommentRepository(retrofit.create(ChapterCommentApi::class.java),
            retrofit.create(ChapterCommentFeedbackApi::class.java))
    }

    val quoteRepository by lazy { QuoteRepository(retrofit.create<QuoteApi>(), retrofit.create<QuoteCardApi>()) }
    val cardDesignRepository by lazy {
        CardDesignRepository(quoteRepository, StoredCards(cardMediaRepository, sessionStore), appScope)
    }

    val passageRepository: PassageRepository by lazy {
        PassageRepository(passageActivityApi, passageCommentApi).also { sessionStore.register(it.activities) }
    }

    val anchorRepository by lazy { AnchorRepository(retrofit.create(AnnotationAnchorApi::class.java)) }

    private val libraryMembership by lazy { LibraryMembership(sessionStore::userId) }

    val shelfFilingRepository by lazy {
        ShelfFilingRepository(retrofit.create(LibraryFilingApi::class.java), retrofit.create(ShelfOrderApi::class.java),
            retrofit.create(ShelfPreferenceApi::class.java), retrofit.create(CategoryApi::class.java),
            libraryMembership)
    }

    val libraryBrowseRepository by lazy {
        LibraryBrowseRepository(
            retrofit.create(LibraryBrowseApi::class.java),
            retrofit.create(LibraryBatchApi::class.java),
            retrofit.create(LibraryMarkApi::class.java),
            novelReadingRepository::resume,
            libraryMembership,
            offline.historyChanges,
        )
    }

    val libraryRepository by lazy {
        LibraryRepository(retrofit.create(LibraryEntryApi::class.java), libraryMembership, libraryCoverHeaders::byNovel)
    }

    val libraryUpdateSettingsStore by lazy { LibraryUpdateSettingsStore(appContext) }
    val libraryUpdateRequests by lazy { LibraryUpdateRequestStore() }
    val libraryRefreshRepository by lazy {
        extensions.libraryRefresh(retrofit.create(LibraryNewsApi::class.java), libraryUpdateSettingsStore,
            sessionStore::userId)
    }

    val libraryEditionRepository by lazy {
        LibraryEditionRepository(retrofit.create(LibraryEditionApi::class.java), libraryMembership)
    }

    val libraryCoverHeaders by lazy { extensions.libraryCoverHeaders(libraryEditionRepository::editions) }

    val editionMoveRepository by lazy {
        EditionMoveRepository(libraryEditionRepository, extensions.sourceNovelRepository, sheetReports, chapterApi,
            sheetLookup::remember)
    }

    val novelReadingRepository by lazy { offline.readingRepository(retrofit.create(NovelReadingApi::class.java)) }
    val progressRepository by lazy { offline.progressRepository(retrofit.create(ChapterProgressApi::class.java)) }
    val historyRepository by lazy { HistoryRepository(retrofit.create(HistoryApi::class.java)) }
    val updatesRepository by lazy {
        val snapshots = UpdatesSnapshotStore(File(appContext.noBackupFilesDir, "updates"), sessionStore::userId,
            network.json, Dispatchers.IO)
        UpdatesRepository(retrofit.create(UpdatesApi::class.java), snapshots)
    }

    val reviewRepository by lazy { ReviewRepository(retrofit.create(ReviewApi::class.java)) }
    val favoriteRepository by lazy { FavoriteRepository(retrofit.create(ChapterFavoriteApi::class.java)) }
    val chapterActivityRepository by lazy {
        ChapterActivityRepository(progressRepository, favoriteRepository).also(sessionStore::register)
    }

    private val memberProfiles by lazy { retrofit.create(MemberProfileApi::class.java) }

    private val socialFeed by lazy { retrofit.create(SocialFeedApi::class.java) }
    private val publishing by lazy {
        PublishingGraph(appContext, retrofit, socialFeed, appScope, sessionStore, cardDesignRepository::ensure)
    }

    fun feedRepository(community: Boolean) = SocialFeedRepository(socialFeed, community)

    val socialPublicationRepository get() = publishing.publications
    val composer: PublishingGraph get() = publishing

    val memberRepository by lazy { MemberRepository(memberProfiles, socialFeed, sessionStore::userId) }
    val profileContentRepository by lazy { ProfileContentRepository(socialFeed,
        retrofit.create(SocialPublicationApi::class.java), retrofit.create(MemberCommentsApi::class.java),
        retrofit.create(MemberStatsApi::class.java), memberProfiles, publishing.outbox) }

    val relationshipRepository by lazy {
        RelationshipRepository(retrofit.create(MemberFollowApi::class.java),
            retrofit.create(MemberSafetyApi::class.java), retrofit.create(MemberSuggestionApi::class.java))
    }

    val userRepository: UserRepository by lazy {
        val chapterMentionApi = retrofit.create(ChapterMentionApi::class.java)
        val passageMentionApi = retrofit.create(PassageMentionApi::class.java)

        UserRepository(profileApi, chapterMentionApi, passageMentionApi, ownBannerStore, ownAvatarStore)
    }

    val ownBannerStore: OwnBannerStore by lazy { OwnBannerStore(appContext) }
    val ownAvatarStore: OwnAvatarStore by lazy { OwnAvatarStore(appContext) }

    private val inboxUnread by lazy { InboxUnreadRepository(socialInbox, InboxUnreadStore(appContext, sessionStore)) }
    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(notificationApi, inboxUnread).also(sessionStore::register)
    }

    val inboxRepository by lazy { InboxRepository(inboxUnread, notificationRepository) }

    internal val discussionUpdates by lazy {
        DiscussionUpdatesRepository(chapterLiveRepository, notificationRepository)
    }

    internal val readerDiscussions by lazy {
        ReaderDiscussions(userRepository, gifRepository, appScope, gifFavoritesRepository)
    }

    /**
     * Builds on a worker what the panels of the reader build when they first compose: the emoji habits and the
     * favourite GIFs decoded from their preferences, and the clients of the comments, passages and quotes. The reader
     * calls it while its chapter loads, so that the frame that shows the text does not read the disk.
     */
    fun prepareReader() {
        appScope.launch {
            reactionPaletteRepository
            readerDiscussions
            commentRepository
            passageRepository
            anchorRepository
            quoteRepository
        }
    }

    val gifRepository: GifRepository by lazy { GifRepository(retrofit.create(GifApi::class.java)) }
    val reactionPaletteRepository by lazy {
        val habits = ReactionFrequencyStore(appContext).also(sessionStore::register)

        ReactionPaletteRepository(retrofit.create(ReactionFrequencyApi::class.java),
            EmojiCatalogStore(appContext, Dispatchers.IO), habits)
    }

    val chapterLiveRepository: ChapterLiveRepository by lazy {
        val chapters = retrofit.create(ChapterLiveRemoteApi::class.java)
        val device = suspend { withContext(Dispatchers.IO) { installation.id() } }

        ChapterLiveRepository(
            liveApi = FollowedChapterLiveApi(liveStreamTap, messagingLiveRepository.events,
                follow = { chapterId -> safeApiCall { chapters.follow(chapterId, device()) } },
                unfollow = { chapterId -> safeApiCall { chapters.unfollow(chapterId, device()) } },
                scope = appScope),
            scope = appScope,
        )
    }

    val releaseRepository: ReleaseRepository by lazy {
        ReleaseRepository(
            releaseApi = retrofit.create(ReleaseApi::class.java),
            downloadClient = network.downloadClient,
            downloadDirectory = ReleaseRepository.downloadDirectory(appContext),
            ioDispatcher = Dispatchers.IO,
            installedVersion = BuildConfig.VERSION_NAME,
        )
    }

    val releaseStore: ReleaseStore by lazy { ReleaseStore(appContext) }

    val pushStore: PushStore by lazy { PushStore(appContext) }

    val appLanguageStore: AppLanguageStore by lazy { AppLanguageStore(appContext) }

    val pushDeviceRepository: PushDeviceRepository by lazy {
        PushDeviceRepository(
            pushDeviceApi = retrofit.create(PushDeviceApi::class.java),
            tokens = FirebasePushTokenSource(appContext),
            store = pushStore,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }
}

/** What the application implements, so that a ViewModel factory finds the container without importing the app. */
interface AppContainerOwner {
    val appContainer: AppContainer
}

/** The container of the application, from the extras a ViewModel factory receives. */
fun CreationExtras.appContainer(): AppContainer =
    (checkNotNull(this[APPLICATION_KEY]) as AppContainerOwner).appContainer
