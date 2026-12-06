package com.novelrealm.module.social.memberstats;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsPeriod;

/**
 * The reading stats of a member. The member always sees them; another member only when the profile is readable and the
 * member chose to show them, else the answer is the one of a missing member. {@code tz} is the zone the days and hours
 * are counted in, an IANA name.
 */
@RestController
@RequestMapping("/api/members/{id}/stats")
class MemberStatsController {

    private final MemberStatsService stats;

    MemberStatsController(MemberStatsService stats) {
        this.stats = stats;
    }

    @GetMapping
    MemberStatsResponse stats(@PathVariable long id, @RequestParam(defaultValue = "YEAR") StatsPeriod period,
            @RequestParam(defaultValue = "UTC") String tz, @RequestParam(defaultValue = "false") boolean preview,
            Authentication auth) {
        return stats.stats(auth.getName(), new MemberStatsRequest(id, period, tz, preview));
    }
}
