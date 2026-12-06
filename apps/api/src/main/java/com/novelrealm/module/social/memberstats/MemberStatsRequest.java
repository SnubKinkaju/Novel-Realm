package com.novelrealm.module.social.memberstats;

import java.time.DateTimeException;
import java.time.ZoneId;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.memberstats.MemberStatsResponse.StatsPeriod;

record MemberStatsRequest(long member, StatsPeriod period, String tz, boolean preview) {

    ZoneId zone() {
        try {
            return ZoneId.of(tz);
        } catch (DateTimeException failure) {
            throw SocialAccessService.invalid("Fuseau horaire inconnu.");
        }
    }
}
