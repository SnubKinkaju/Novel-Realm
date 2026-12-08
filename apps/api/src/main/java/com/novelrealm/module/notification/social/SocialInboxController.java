package com.novelrealm.module.notification.social;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/social/notifications")
class SocialInboxController {

    private final SocialInboxService inbox;

    SocialInboxController(SocialInboxService inbox) {
        this.inbox = inbox;
    }

    @GetMapping
    SocialInboxResponse notifications(@RequestParam(defaultValue = "false") boolean unreadOnly, @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") int limit, Authentication auth) {
        return inbox.list(auth.getName(), unreadOnly, cursor, limit);
    }

    @PutMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@PathVariable String id, Authentication auth) {
        inbox.read(auth.getName(), id);
    }

    @PutMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(Authentication auth) {
        inbox.readAll(auth.getName());
    }
}
