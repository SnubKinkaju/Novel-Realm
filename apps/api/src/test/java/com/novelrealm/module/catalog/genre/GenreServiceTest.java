package com.novelrealm.module.catalog.genre;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, GenreService.class})
class GenreServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private GenreService genreService;

    @Test
    void listsEveryGenreWithItsId() {
        GenreEntity fantasy = entities.persist(new GenreEntity("Fantasy"));

        assertThat(genreService.findAll()).containsExactly(new GenreResponse(fantasy.getId(), "Fantasy"));
    }
}
