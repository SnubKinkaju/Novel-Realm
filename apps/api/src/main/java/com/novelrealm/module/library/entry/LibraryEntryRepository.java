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

    @Query("select e.editionId from LibraryEntryEntity e where e.userId = :userId and e.editionId in :editionIds")
    List<Long> findEditionIdsOfUserAmong(
            @Param("userId") Long userId, @Param("editionIds") Collection<Long> editionIds);

    long countByUserId(Long userId);

    @Query("select e.userId from LibraryEntryEntity e where e.editionId = :editionId and e.status in :statuses")
    List<Long> findUserIdsByEditionIdAndStatusIn(
            @Param("editionId") Long editionId, @Param("statuses") Collection<ReadingStatus> statuses);
}
