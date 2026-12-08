package com.novelrealm.module.library.preference;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/library/preferences")
class ShelfPreferenceController {
    private final ShelfPreferenceService service;

    ShelfPreferenceController(ShelfPreferenceService service) {
        this.service = service;
    }

    @GetMapping
    ShelfPreferenceResponse get(Authentication auth) {
        return service.get(auth.getName());
    }

    @PutMapping
    ShelfPreferenceResponse set(@Valid @RequestBody ShelfPreferenceResponse body, Authentication auth) {
        return service.set(auth.getName(), body);
    }
}
