package com.novelrealm.module.catalog.genre;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class GenreService {
    private final GenreRepository genreRepository;

    GenreService(GenreRepository genreRepository) {
        this.genreRepository = genreRepository;
    }

    @Transactional(readOnly = true)
    List<GenreResponse> findAll() {
        return genreRepository.findAll().stream().map(GenreResponse::from).toList();
    }
}
