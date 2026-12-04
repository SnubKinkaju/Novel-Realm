package com.novelrealm.module.reading.favorite;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;

/** The chapters a reader bookmarked. The reader is the signed-in email. */
@Service
public class ChapterFavoriteService {

    private final ChapterFavoriteRepository favoriteRepository;
    private final UserDirectoryService userDirectory;
    private final ChapterCatalogService chapterCatalog;

    ChapterFavoriteService(
            ChapterFavoriteRepository favoriteRepository,
            UserDirectoryService userDirectory,
            ChapterCatalogService chapterCatalog) {
        this.favoriteRepository = favoriteRepository;
        this.userDirectory = userDirectory;
        this.chapterCatalog = chapterCatalog;
    }

    @Transactional
    ChapterFavoriteResponse add(String email, Long chapterId) {
        Long userId = userDirectory.requireIdByEmail(email);

        if (favoriteRepository.existsByUserIdAndChapterId(userId, chapterId)) {
            throw new ChapterAlreadyFavoritedException(chapterId);
        }

        ChapterResponse chapter = chapterCatalog.requireChapter(chapterId);
        ChapterFavoriteEntity favorite = favoriteRepository.save(new ChapterFavoriteEntity(userId, chapterId));

        return ChapterFavoriteResponse.from(favorite, chapter);
    }

    @Transactional
    void remove(String email, Long chapterId) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterFavoriteEntity favorite = favoriteRepository.findByUserIdAndChapterId(userId, chapterId)
                .orElseThrow(() -> new ChapterFavoriteNotFoundException(chapterId));
        favoriteRepository.delete(favorite);
    }

    /** The reader's favorites among the chapters of a novel, the latest first. */
    @Transactional(readOnly = true)
    List<ChapterFavoriteResponse> listForNovel(String email, Long novelId) {
        Long userId = userDirectory.requireIdByEmail(email);

        return toResponses(favoriteRepository.findInNovelNewestFirst(userId, novelId));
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

    private List<ChapterFavoriteResponse> toResponses(List<ChapterFavoriteEntity> favorites) {
        Map<Long, ChapterResponse> chapters = chapterCatalog.chaptersByIds(
                favorites.stream().map(ChapterFavoriteEntity::getChapterId).toList());
        return favorites.stream()
                .map(favorite -> ChapterFavoriteResponse.from(favorite, chapters.get(favorite.getChapterId())))
                .toList();
    }
}
