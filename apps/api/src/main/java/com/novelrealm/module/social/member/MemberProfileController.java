package com.novelrealm.module.social.member;

import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.social.member.MemberProfileResponse.SharedShelfNovelResponse;
import com.novelrealm.platform.web.CursorPageResponse;

@RestController
@RequestMapping("/api")
class MemberProfileController {

    private final MemberProfileService profiles;
    private final SocialPreferencesService preferences;

    MemberProfileController(MemberProfileService profiles, SocialPreferencesService preferences) {
        this.profiles = profiles;
        this.preferences = preferences;
    }

    @GetMapping("/members/{id}/profile")
    MemberProfileResponse profile(@PathVariable long id, @RequestParam(defaultValue = "false") boolean preview,
            Authentication auth) {
        return profiles.profile(auth.getName(), id, preview);
    }

    @GetMapping("/members/{id}/shelves/{shelfId}/novels")
    CursorPageResponse<SharedShelfNovelResponse> shelfNovels(@PathVariable long id, @PathVariable long shelfId,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return profiles.shelf(auth.getName(), id, shelfId, cursor, limit);
    }

    @GetMapping("/me/social-preferences")
    SocialPreferencesResponse preferences(Authentication auth) {
        return preferences.get(auth.getName());
    }

    @PatchMapping("/me/social-preferences")
    SocialPreferencesResponse updatePreferences(@Valid @RequestBody SocialPreferencesRequest request, Authentication auth) {
        return preferences.update(auth.getName(), request);
    }

    @PutMapping("/me/pinned-post")
    SocialPreferencesResponse pin(@Valid @RequestBody PinnedPostRequest request, Authentication auth) {
        return preferences.pin(auth.getName(), request.postId());
    }

    @DeleteMapping("/me/pinned-post")
    SocialPreferencesResponse unpin(Authentication auth) {
        return preferences.unpin(auth.getName());
    }
}
