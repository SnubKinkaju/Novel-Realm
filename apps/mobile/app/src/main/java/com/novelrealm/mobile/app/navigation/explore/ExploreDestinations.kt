package com.novelrealm.mobile.app.navigation.explore

import androidx.compose.animation.ContentTransform
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.tabEnter
import com.novelrealm.mobile.core.designsystem.motion.tabExit
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.explore.catalog.ExploreNavigation
import com.novelrealm.mobile.feature.explore.extensiondetails.ExtensionDetailsNavigation
import com.novelrealm.mobile.feature.explore.extensiondetails.ExtensionDetailsRoute
import com.novelrealm.mobile.feature.explore.extensiondetails.ExtensionDetailsScreen
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchNavigation
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchRoute
import com.novelrealm.mobile.feature.explore.globalsearch.GlobalSearchScreen
import com.novelrealm.mobile.feature.explore.languages.LanguageFilterNavigation
import com.novelrealm.mobile.feature.explore.languages.LanguageFilterRoute
import com.novelrealm.mobile.feature.explore.languages.LanguageFilterScreen
import com.novelrealm.mobile.feature.explore.migratenovels.MigrateNovelsRoute
import com.novelrealm.mobile.feature.explore.sourcebrowse.BrowseSourceNavigation
import com.novelrealm.mobile.feature.explore.sourcebrowse.BrowseSourceRoute
import com.novelrealm.mobile.feature.explore.sourcebrowse.BrowseSourceScreen
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.novel.source.SourceNovelNavigation
import com.novelrealm.mobile.feature.novel.source.SourceNovelRoute
import com.novelrealm.mobile.feature.novel.source.SourceNovelScreen
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.review.overview.ReviewsRoute
import com.novelrealm.mobile.feature.webview.page.WebViewRoute

/**
 * The screens Explorer opens over the tabs: a source, the global search, the languages, the details of an extension, a
 * novel of a site. A novel the server knows opens as the server's page.
 */
internal fun EntryProviderScope<NavKey>.exploreDestinations(stack: RouteStack) {
    screen<BrowseSourceRoute>(stack) { nav ->
        val sourceId = nav.route<BrowseSourceRoute>().sourceId

        BrowseSourceScreen(BrowseSourceNavigation(nav.back,
            onOpenNovel = { novel, knownId -> nav.navigate(novel.route(sourceId, knownId)) },
            onOpenWebView = { url, title -> nav.navigate(WebViewRoute(url, title)) }))
    }

    screen<GlobalSearchRoute>(stack) { nav ->
        GlobalSearchScreen(GlobalSearchNavigation(nav.back,
            onOpenNovel = { sourceId, novel, knownId -> nav.navigate(novel.route(sourceId, knownId)) },
            onOpenSource = { sourceId, query -> nav.navigate(BrowseSourceRoute(sourceId, query = query)) }))
    }

    screen<LanguageFilterRoute>(stack) { nav -> LanguageFilterScreen(LanguageFilterNavigation(nav.back)) }
    screen<ExtensionDetailsRoute>(stack) { nav ->
        ExtensionDetailsScreen(ExtensionDetailsNavigation(nav.back,
            onOpenSite = { url, name -> nav.navigate(WebViewRoute(url, name)) }))
    }

    screen<SourceNovelRoute>(stack) { nav ->
        val sourceId = nav.route<SourceNovelRoute>().sourceId

        SourceNovelScreen(SourceNovelNavigation(nav.back,
            onGlobalSearch = { query -> nav.navigate(GlobalSearchRoute(query)) },
            onGenre = { genre -> nav.move { searchGenre(sourceId, genre) } },
            onOpenWebView = { url, title -> nav.navigate(WebViewRoute(url, title)) },
            onReported = { handover ->
                nav.move {
                    pop()
                    push(handover.request?.routeOf(handover.novelId) ?: NovelDetailRoute(handover.novelId))
                    handover.chapterId?.let { push(ReaderRoute(handover.novelId, it)) }
                    handover.sitePage?.let { page -> push(WebViewRoute(page.url, page.title)) }

                    if (handover.rate) push(ReviewsRoute(handover.novelId, edit = true))
                }
            }))
    }
}

/** The page of a novel read on its site fades into the page of the server's novel that takes its place. */
internal fun NrMotion.handover(from: NavKey?, to: NavKey?): ContentTransform? =
    if (from !is SourceNovelRoute || to !is NovelDetailRoute) null
    else ContentTransform(tabEnter(), tabExit(), sizeTransform = null)

/** The screens the two pages of Explorer open over the shell, through [open]. */
internal fun exploreNavigation(open: (Any) -> Unit) = ExploreNavigation(
    onOpenSource = { sourceId, latest -> open(BrowseSourceRoute(sourceId, latest)) },
    onGlobalSearch = { open(GlobalSearchRoute()) },
    onLanguages = { sources -> open(LanguageFilterRoute(sources)) },
    onOpenSite = { url, name -> open(WebViewRoute(url, name)) },
    onMigrateSource = { siteKey -> open(MigrateNovelsRoute(siteKey)) },
    onExtensionDetails = { key -> open(ExtensionDetailsRoute(key)) },
)

internal fun SNovel.route(sourceId: Long, knownId: Long? = null): NavKey =
    knownId?.let(::NovelDetailRoute) ?: SourceNovelRoute(sourceId, url, title, thumbnailUrl,
        memo.takeIf { it.isNotEmpty() }?.toString())

/**
 * Mihon's genre tap: over the browse of the same source, the page closes and that browse searches the genre in its
 * place; otherwise a browse of the source opens on it.
 */
internal fun RouteStack.searchGenre(sourceId: Long, genre: String) {
    val below = routes.getOrNull(routes.lastIndex - 1)

    if (below is BrowseSourceRoute && below.sourceId == sourceId) {
        pop()
        pop()
    }

    push(BrowseSourceRoute(sourceId, query = genre, genre = true))
}
