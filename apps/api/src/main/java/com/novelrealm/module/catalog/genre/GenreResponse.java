package com.novelrealm.module.catalog.genre;

public record GenreResponse(Long id, String name) {

    public static GenreResponse from(GenreEntity genre) {
        return new GenreResponse(genre.getId(), genre.getName());
    }
}
