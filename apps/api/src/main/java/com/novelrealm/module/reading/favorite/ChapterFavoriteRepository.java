package com.novelrealm.module.reading.favorite;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ChapterFavoriteRepository extends JpaRepository<ChapterFavoriteEntity, ChapterFavoriteId> {

    Optional<ChapterFavoriteEntity> findByUserIdAndChapterId(Long userId, Long chapterId);

    boolean existsByUserIdAndChapterId(Long userId, Long chapterId);

    long countByUserId(Long userId);

    List<ChapterFavoriteEntity> findByUserIdOrderByFavoritedAtDesc(Long userId);

    @Query(value = """
            SELECT favorite.* FROM chapter_favorite favorite
            JOIN chapters chapter ON chapter.id = favorite.chapter_id
            WHERE favorite.user_id = :userId AND chapter.novel_id = :novelId
            ORDER BY favorite.favorited_at DESC
            """, nativeQuery = true)
    List<ChapterFavoriteEntity> findInNovelNewestFirst(@Param("userId") Long userId, @Param("novelId") Long novelId);
}
