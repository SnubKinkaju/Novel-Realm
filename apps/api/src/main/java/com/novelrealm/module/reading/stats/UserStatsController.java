package com.novelrealm.module.reading.stats;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
class UserStatsController {

    private final UserStatsService userStatsService;

    UserStatsController(UserStatsService userStatsService) {
        this.userStatsService = userStatsService;
    }

    @GetMapping("/me/stats")
    ResponseEntity<UserStatsResponse> myStats(Authentication authentication) {
        return ResponseEntity.ok(userStatsService.getStats(authentication.getName()));
    }
}
