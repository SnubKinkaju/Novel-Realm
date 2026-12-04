package com.novelrealm.module.library.entry;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface LibraryEntryRepository extends JpaRepository<LibraryEntryEntity, LibraryEntryId> {

    List<LibraryEntryEntity> findByUserIdOrderByAddedAtDesc(Long userId);

    Optional<LibraryEntryEntity> findByUserIdAndNovelId(Long userId, Long novelId);

    boolean existsByUserIdAndNovelId(Long userId, Long novelId);

    long countByUserId(Long userId);
}
