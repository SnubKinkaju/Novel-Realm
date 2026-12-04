package com.novelrealm.module.library.entry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface LibraryEntryRepository extends JpaRepository<LibraryEntryEntity, LibraryEntryId> {

    List<LibraryEntryEntity> findByUserIdOrderByAddedAtDesc(Long userId);

    Optional<LibraryEntryEntity> findByUserIdAndNovelId(Long userId, Long novelId);

    boolean existsByUserIdAndNovelId(Long userId, Long novelId);

    long countByUserId(Long userId);

    @Query("select e.userId from LibraryEntryEntity e where e.novelId = :novelId and e.status in :statuses")
    List<Long> findUserIdsByNovelIdAndStatusIn(
            @Param("novelId") Long novelId, @Param("statuses") Collection<ReadingStatus> statuses);
}
