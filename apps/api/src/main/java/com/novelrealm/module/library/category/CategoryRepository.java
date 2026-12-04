package com.novelrealm.module.library.category;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** The queries that return categories load their novel ids in the same statement. */
interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

    @EntityGraph(attributePaths = "novelIds")
    List<CategoryEntity> findByUserIdOrderByNameAsc(Long userId);

    @EntityGraph(attributePaths = "novelIds")
    Optional<CategoryEntity> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndName(Long userId, String name);
}
