package com.novelrealm.module.messaging.candidate;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.messaging.access.MessagingAccessService;
import com.novelrealm.platform.web.CursorPageResponse;

@RestController
@RequestMapping("/api/messaging/candidates")
class MessagingCandidateController {

    private final MessagingAccessService access;
    private final MessagingCandidateService candidates;

    MessagingCandidateController(MessagingAccessService access, MessagingCandidateService candidates) {
        this.access = access;
        this.candidates = candidates;
    }

    @GetMapping
    CursorPageResponse<MessagingCandidateResponse> candidates(@RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) @Nullable String cursor, @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return candidates.list(access.viewer(auth.getName()), q, cursor, limit);
    }

    @GetMapping("/{memberId}")
    MessagingCandidateResponse candidate(@PathVariable long memberId, Authentication auth) {
        return candidates.one(access.viewer(auth.getName()), memberId);
    }
}
