package com.novelrealm.module.social.moderation;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.account.admin.AdminAccessService;

/** « Masquer » for a member, and the takedown and the re-anchoring of a post for an admin. */
@RestController
@RequestMapping("/api")
class PostModerationController {

    private final PostModerationService moderation;
    private final AdminAccessService admins;

    PostModerationController(PostModerationService moderation, AdminAccessService admins) {
        this.moderation = moderation;
        this.admins = admins;
    }

    @PutMapping("/social/posts/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void hide(@PathVariable long id, Authentication auth) {
        moderation.hide(auth.getName(), id, true);
    }

    @DeleteMapping("/social/posts/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unhide(@PathVariable long id, Authentication auth) {
        moderation.hide(auth.getName(), id, false);
    }

    @PutMapping("/admin/social/posts/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void takeDown(@PathVariable long id, Authentication auth) {
        admins.require(auth);
        moderation.takeDown(id, true);
    }

    @DeleteMapping("/admin/social/posts/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@PathVariable long id, Authentication auth) {
        admins.require(auth);
        moderation.takeDown(id, false);
    }

    @PutMapping("/admin/social/posts/{id}/chapter")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void anchor(@PathVariable long id, @Valid @RequestBody PostChapterRequest request, Authentication auth) {
        admins.require(auth);
        moderation.anchor(id, request.chapterId());
    }
}
