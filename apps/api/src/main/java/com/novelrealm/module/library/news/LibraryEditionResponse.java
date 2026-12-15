package com.novelrealm.module.library.news;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

/**
 * A novel of a member's library as an update of the library reads it: the edition the member follows it through, where
 * its source publishes it, what the member read of it, and the last chapter the server holds.
 *
 * @param title               the title of the work, which orders the update
 * @param status              the status of the work: an update may skip a completed novel
 * @param categoryIds         the member's categories that hold the novel, which an update includes or excludes
 * @param totalChapters       the chapters of the edition the server holds
 * @param readChapters        those of them the member read
 * @param latestChapterNumber the highest {@code chapterNumber} of the edition, null while it holds no chapter: the app
 *                            asks the news after it
 * @param edition             the edition the member follows the novel through
 */
record LibraryEditionResponse(
        Long novelId, String title, NovelStatus status, List<Long> categoryIds, long totalChapters, long readChapters,
        @Nullable Integer latestChapterNumber, EditionResponse edition) {}
