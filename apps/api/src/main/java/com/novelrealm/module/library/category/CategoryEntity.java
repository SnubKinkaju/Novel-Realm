package com.novelrealm.module.library.category;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/** A named shelf of a reader's novels; a reader never has two categories of the same name. */
@Entity
@Table(name = "categories")
class CategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false, length = CategoryNameRequest.MAX_NAME_LENGTH)
    private String name;

    @ElementCollection
    @CollectionTable(name = "category_novel", joinColumns = @JoinColumn(name = "category_id"))
    @Column(name = "novel_id")
    private Set<Long> novelIds = new HashSet<>();

    protected CategoryEntity() {
    }

    CategoryEntity(Long userId, String name) {
        this.userId = userId;
        this.name = name;
    }

    void addNovel(Long novelId) {
        novelIds.add(novelId);
    }

    void removeNovel(Long novelId) {
        novelIds.remove(novelId);
    }

    Long getId() {
        return Objects.requireNonNull(id, "The category is not saved yet");
    }

    Long getUserId() {
        return userId;
    }

    String getName() {
        return name;
    }

    void setName(String name) {
        this.name = name;
    }

    Set<Long> getNovelIds() {
        return Collections.unmodifiableSet(novelIds);
    }
}
