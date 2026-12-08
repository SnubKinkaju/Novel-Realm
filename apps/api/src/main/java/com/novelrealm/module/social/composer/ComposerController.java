package com.novelrealm.module.social.composer;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ComposerController {

    private final ComposerService composer;

    ComposerController(ComposerService composer) {
        this.composer = composer;
    }

    @GetMapping("/social/composer")
    ComposerContextResponse context(Authentication auth) {
        return composer.context(auth.getName());
    }

    /** The novels a post may name: the member's, by last read, or those whose title matches [q]. */
    @GetMapping("/social/composer/novels")
    List<AnchorNovelResponse> novels(@RequestParam(required = false) @Nullable String q, Authentication auth) {
        return composer.novels(auth.getName(), q);
    }

    @PutMapping("/me/community-terms")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void acceptTerms(Authentication auth) {
        composer.acceptTerms(auth.getName());
    }
}
