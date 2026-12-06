package com.novelrealm.module.library.category;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The categories of the signed-in reader: the user always comes from the authentication, never from the URL. */
@RestController
@RequestMapping("/api/categories")
class CategoryController {

    private final CategoryService categoryService;

    CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    List<CategoryDetailResponse> list(Authentication authentication) {
        return categoryService.listForUser(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CategoryDetailResponse create(@Valid @RequestBody CategoryNameRequest request, Authentication authentication) {
        return categoryService.create(authentication.getName(), request.name());
    }

    @GetMapping("/{id}")
    CategoryDetailResponse detail(@PathVariable Long id, Authentication authentication) {
        return categoryService.getDetail(authentication.getName(), id);
    }

    @PatchMapping("/{id}")
    CategoryDetailResponse rename(
            @PathVariable Long id,
            @Valid @RequestBody CategoryNameRequest request,
            Authentication authentication) {
        return categoryService.rename(authentication.getName(), id, request.name());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean onlyIfEmpty,
            Authentication authentication) {
        categoryService.delete(authentication.getName(), id, onlyIfEmpty);
    }

    @PostMapping("/{id}/novels")
    CategoryDetailResponse addNovel(
            @PathVariable Long id,
            @Valid @RequestBody AddNovelToCategoryRequest request,
            Authentication authentication) {
        return categoryService.addNovel(authentication.getName(), id, request.novelId());
    }

    @DeleteMapping("/{id}/novels/{novelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeNovel(
            @PathVariable Long id, @PathVariable Long novelId, Authentication authentication) {
        categoryService.removeNovel(authentication.getName(), id, novelId);
    }
}
