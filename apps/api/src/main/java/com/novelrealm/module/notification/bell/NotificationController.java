package com.novelrealm.module.notification.bell;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Parameter;

import com.novelrealm.platform.web.PageResponse;

/**
 * The bell of the signed-in user: no user id in the paths, nobody reads another's bell. The unread count is a route of
 * its own because the app asks for it each time it comes to the foreground: it costs a count, not a page.
 */
@RestController
@RequestMapping("/api/notifications")
class NotificationController {

    private final NotificationService notificationService;

    NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * The bell, the newest first. With {@code after}, the highest seq the client holds, only what came or grew since,
     * the oldest first: the client reads page 0, moves {@code after} to the last seq of the page, and asks again until
     * a page comes back empty.
     */
    @GetMapping
    PageResponse<NotificationResponse> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @Parameter(description = "The highest seq the client holds. Above 0, the page holds only the notifications"
                    + " that came or grew since, in ascending seq: read page 0, move after to the last seq of the page,"
                    + " and ask again. 0, the default, lists the bell newest first by pages.")
            @RequestParam(defaultValue = "0") long after,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return PageResponse.from(notificationService.list(authentication.getName(), unreadOnly, after, page, size));
    }

    /** One notification, which a push names by its id. */
    @GetMapping("/{id}")
    NotificationResponse get(@PathVariable Long id, Authentication authentication) {
        return notificationService.get(authentication.getName(), id);
    }

    @GetMapping("/unread-count")
    UnreadCountResponse unreadCount(Authentication authentication) {
        return new UnreadCountResponse(notificationService.unreadCount(authentication.getName()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@PathVariable Long id, Authentication authentication) {
        notificationService.markRead(authentication.getName(), id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(Authentication authentication) {
        notificationService.markAllRead(authentication.getName());
    }
}
