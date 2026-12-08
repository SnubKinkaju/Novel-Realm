package com.novelrealm.module.library.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;

@WebMvcTest(controllers = CategoryController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@WithMockUser(CategoryControllerTest.EMAIL)
class CategoryControllerTest {

    static final String EMAIL = "reader@example.com";

    private static final CategoryDetailResponse SHELF = new CategoryDetailResponse(11L, "Shelf", List.of(
            new NovelResponse(7L, "Title", "Author", "Description", null, NovelStatus.COMPLETED, Instant.EPOCH)));

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void listsTheCategoriesWithTheirNovels() {
        when(categoryService.listForUser(EMAIL)).thenReturn(List.of(SHELF));

        assertThat(mvc.get().uri("/api/categories"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        [{"id": 11, "name": "Shelf", "novels": [{"id": 7, "status": "COMPLETED"}]}]
                        """);
    }

    @Test
    void createsACategoryWithCreated() {
        when(categoryService.create(EMAIL, "Shelf")).thenReturn(SHELF);

        assertThat(mvc.post().uri("/api/categories").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Shelf\"}"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().extractingPath("$.name").isEqualTo("Shelf");
    }

    @Test
    void rejectsABlankName() {
        assertThat(mvc.post().uri("/api/categories").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors.name").isEqualTo("Le nom de l'étagère est obligatoire");

        verify(categoryService, never()).create(anyString(), anyString());
    }

    @Test
    void answersConflictForANameAlreadyUsed() {
        when(categoryService.create(EMAIL, "Shelf")).thenThrow(new CategoryNameAlreadyUsedException("Shelf"));

        assertThat(mvc.post().uri("/api/categories").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Shelf\"}"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.message").isEqualTo("Vous avez déjà une étagère nommée « Shelf »");
    }

    @Test
    void answersTheDetailOfACategory() {
        when(categoryService.getDetail(EMAIL, 11L)).thenReturn(SHELF);

        assertThat(mvc.get().uri("/api/categories/11"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.novels[0].id").isEqualTo(7);
    }

    @Test
    void answersNotFoundForACategoryOfAnotherReader() {
        when(categoryService.getDetail(EMAIL, 12L)).thenThrow(new CategoryNotFoundException(12L));

        assertThat(mvc.get().uri("/api/categories/12"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 404, "message": "Aucune étagère trouvée avec l'id 12"}
                        """);
    }

    @Test
    void renamesACategory() {
        when(categoryService.rename(EMAIL, 11L, "Shelf")).thenReturn(SHELF);

        assertThat(mvc.patch().uri("/api/categories/11").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Shelf\"}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.name").isEqualTo("Shelf");
    }

    @Test
    void deletesACategoryWithNoContent() {
        assertThat(mvc.delete().uri("/api/categories/11").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(categoryService).delete(EMAIL, 11L, false);
    }

    @Test
    void addsANovelToACategory() {
        when(categoryService.addNovel(EMAIL, 11L, 7L)).thenReturn(SHELF);

        assertThat(mvc.post().uri("/api/categories/11/novels").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novelId\":7}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.novels[0].id").isEqualTo(7);
    }

    @Test
    void removesANovelFromACategoryWithNoContent() {
        assertThat(mvc.delete().uri("/api/categories/11/novels/7").with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        verify(categoryService).removeNovel(EMAIL, 11L, 7L);
    }
}
