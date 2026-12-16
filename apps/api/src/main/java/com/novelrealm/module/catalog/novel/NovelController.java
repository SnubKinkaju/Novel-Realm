package com.novelrealm.module.catalog.novel;

import java.util.List;
import java.util.Optional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.catalog.locator.LocatorService;
import com.novelrealm.module.catalog.locator.NovelRefResponse;

@RestController
@RequestMapping("/api/novels")
class NovelController {
    private final LocatorService locators;

    NovelController(LocatorService locators) {
        this.locators = locators;
    }

    /**
     * Where the work is read, for a payload that names it by its id alone: the app opens it among its own rows. An id
     * a merge absorbed answers the work that holds its editions now.
     */
    @GetMapping("/{id}")
    NovelRefResponse findById(@PathVariable Long id) {
        return Optional.ofNullable(locators.novels(List.of(id)).get(id))
                .orElseThrow(() -> new NovelNotFoundException(id));
    }
}
