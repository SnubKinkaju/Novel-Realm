package com.novelrealm.module.catalog.genre;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "genres")
public class GenreEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false, unique = true)
    private String name;

    protected GenreEntity() {
    }

    public GenreEntity(String name) {
        this.name = name;
    }

    public Long getId() {
        return Objects.requireNonNull(id, "The genre is not saved yet");
    }

    public String getName() {
        return name;
    }
}
