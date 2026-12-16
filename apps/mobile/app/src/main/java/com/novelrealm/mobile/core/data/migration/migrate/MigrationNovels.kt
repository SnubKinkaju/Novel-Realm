package com.novelrealm.mobile.core.data.migration.migrate

import com.novelrealm.mobile.core.data.chapterlookup.GetChapterSummaryByNovelId
import com.novelrealm.mobile.core.data.migration.search.MigratedNovel
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novellookup.GetNovel

/** A novel of the library on its way to another site, as the migration list shows it. */
data class MigrationRow(
    val novel: Novel,
    val migrated: MigratedNovel,
    val sourceName: String,
    val chapterCount: Long,
    val latestNumber: Double?,
)

/**
 * The migrations of the app: the use case that moves a novel, and the rows of the novels of a migration list, read
 * from the phone's database with the name of their site.
 */
class MigrationNovels(
    private val parts: MigrationParts,
    private val getNovel: GetNovel,
    private val summary: GetChapterSummaryByNovelId,
    flags: () -> Set<MigrationFlag>,
) {

    val migrateNovel = MigrateNovelUseCase(parts, flags)

    suspend fun novel(novelId: Long): Novel? = getNovel.await(novelId)

    suspend fun row(novelId: Long): MigrationRow? {
        val novel = getNovel.await(novelId) ?: return null
        val site = parts.siteOf(novel)
        val chapters = summary.await(novelId)
        val migrated = MigratedNovel(novel.id, novel.title, site.stored?.key.orEmpty(), novel.url)

        return MigrationRow(novel, migrated, site.name ?: novel.source.toString(), chapters.chapterCount,
            chapters.latestChapterNumber)
    }
}
