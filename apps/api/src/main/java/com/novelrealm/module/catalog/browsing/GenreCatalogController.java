package com.novelrealm.module.catalog.browsing;

import org.springframework.beans.TypeMismatchException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.platform.web.PageResponse;

@RestController
class GenreCatalogController {
    private final NovelCatalogService novels;

    GenreCatalogController(NovelCatalogService novels) {
        this.novels = novels;
    }

    @GetMapping("/api/novels/by-genres")
    PageResponse<NovelResponse> search(@ModelAttribute GenreSearchRequest request, BindingResult binding)
            throws MissingServletRequestParameterException {
        FieldError invalid = binding.getFieldError();

        if (invalid != null) {
            throw invalid.unwrap(TypeMismatchException.class);
        }

        if (request.genreIds() == null) {
            throw new MissingServletRequestParameterException("genreIds", "List");
        }

        return PageResponse.from(novels.search(request.criteria(), request.order(),
                NovelSearchService.page(request.page(), request.size())));
    }
}
