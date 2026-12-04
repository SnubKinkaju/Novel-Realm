package com.novelrealm.module.catalog.genre;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.filter.OncePerRequestFilter;

@WebMvcTest(controllers = GenreController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class GenreControllerTest {

    private static final int MULTIPLE_CHOICES = 300;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private GenreService genreService;

    @Test
    @WithMockUser
    void listsTheGenres() {
        when(genreService.findAll()).thenReturn(List.of(new GenreResponse(1L, "Fantasy")));

        assertThat(mvc.get().uri("/api/genres"))
                .hasStatusOk()
                .bodyJson().isStrictlyEqualTo("[{\"id\": 1, \"name\": \"Fantasy\"}]");
    }

    /** The security configuration of the account module answers 401; this slice only proves the call is refused. */
    @Test
    void refusesAnAnonymousReader() {
        assertThat(mvc.get().uri("/api/genres")).satisfies(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(MULTIPLE_CHOICES));

        verifyNoInteractions(genreService);
    }
}
