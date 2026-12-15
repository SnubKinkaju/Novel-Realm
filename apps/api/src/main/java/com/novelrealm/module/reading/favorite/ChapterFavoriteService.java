package com.novelrealm.module.reading.favorite;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

/** The chapters a reader bookmarked. The reader is the signed-in email. */
@Service
public class ChapterFavoriteService {

    private final ChapterFavoriteRepository favoriteRepository;
    private final UserDirectoryService userDirectory;
    private final ChapterCatalogService chapterCatalog;
    private final WorkMergeLogService mergeLog;

    ChapterFavoriteService(
            ChapterFavoriteRepository favoriteRepository,
            UserDirectoryService userDirectory,
            ChapterCatalogService chapterCatalog,
            WorkMergeLogService mergeLog) {
        this.favoriteRepository = favoriteRepository;
        this.userDirectory = userDirectory;
        this.chapterCatalog = chapterCatalog;
        this.mergeLog = mergeLog;
    }

    /**
     * Idempotent: a chapter bookmarked already answers its bookmark. The reader is locked before the read, so that two
     * adds at once, or an add and a bulk bookmark, run one after the other instead of racing to the insert.
     */
    @Transactional
    FavoriteAddition add(String email, Long chapterId) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterResponse chapter = chapterCatalog.requireChapter(chapterId);
        userDirectory.lockWriter(userId);

        Optional<ChapterFavoriteEntity> existing = favoriteRepository.findByUserIdAndChapterId(userId, chapterId);

        if (existing.isPresent()) {
            return new FavoriteAddition(ChapterFavoriteResponse.from(existing.get(), chapter), false);
        }

        ChapterFavoriteEntity favorite = favoriteRepository.save(new ChapterFavoriteEntity(userId, chapterId));

        return new FavoriteAddition(ChapterFavoriteResponse.from(favorite, chapter), true);
    }

    /** Locked as {@link #add} is, so that the loser of two removes at once finds no bookmark instead of a stale one. */
    @Transactional
    void remove(String email, Long chapterId) {
        Long userId = userDirectory.requireIdByEmail(email);
        userDirectory.lockWriter(userId);

        ChapterFavoriteEntity favorite = favoriteRepository.findByUserIdAndChapterId(userId, chapterId)
                .orElseThrow(() -> new ChapterFavoriteNotFoundException(chapterId));
        favoriteRepository.delete(favorite);
    }

    /**
     * The reader's favorites among the chapters of a novel, the latest first; an id a merge absorbed answers those of
     * the work it went to.
     */
    @Transactional(readOnly = true)
    List<ChapterFavoriteResponse> listForNovel(String email, Long novelId) {
        Long userId = userDirectory.requireIdByEmail(email);

        return toResponses(favoriteRepository.findInNovelNewestFirst(userId, mergeLog.currentWorkOf(novelId)));
    }

    /** Every favorite of the reader, the latest first. */
    @Transactional(readOnly = true)
    List<ChapterFavoriteResponse> listForUser(String email) {
        Long userId = userDirectory.requireIdByEmail(email);

        return toResponses(favoriteRepository.findByUserIdOrderByFavoritedAtDesc(userId));
    }

    @Transactional(readOnly = true)
    public long countFavorites(Long userId) {
        return favoriteRepository.countByUserId(userId);
    }

    /** The bookmark of a chapter, and whether it was {@code created} now or there already. */
    record FavoriteAddition(ChapterFavoriteResponse favorite, boolean created) {
    }

    private List<ChapterFavoriteResponse> toResponses(List<ChapterFavoriteEntity> favorites) {
        Map<Long, ChapterResponse> chapters = chapterCatalog.chaptersByIds(
                favorites.stream().map(ChapterFavoriteEntity::getChapterId).toList());
        return favorites.stream()
                .map(favorite -> ChapterFavoriteResponse.from(favorite,
                        Objects.requireNonNull(chapters.get(favorite.getChapterId()))))
                .toList();
    }
}
