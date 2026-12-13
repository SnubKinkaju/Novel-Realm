package com.novelrealm.module.social.access;

import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.novelrealm.platform.web.ApiException;

/**
 * What a member may publish: the community rules accepted first, then at most 20 posts and 40 images a day, and no
 * image from an account younger than a day, so that a fresh account cannot flood the Fil with pictures.
 */
@Service
public class PublicationLimitService {

    static final int POSTS_PER_DAY = 20;
    static final int IMAGES_PER_DAY = 40;

    private final JdbcClient jdbc;

    PublicationLimitService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean termsAccepted(long member) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM social_preference WHERE user_id = ? AND terms_accepted_at IS NOT NULL)")
                .param(member).query(Boolean.class).single();
    }

    public void requireTerms(long member) {
        if (!termsAccepted(member)) {
            throw new ApiException(SocialErrorKind.COMMUNITY_TERMS_REQUIRED);
        }
    }

    public void requirePostQuota(long author) {
        long today = jdbc.sql("SELECT count(*) FROM social_post WHERE author_id = ? AND published_at > now() - interval '1 day'")
                .param(author).query(Long.class).single();

        if (today >= POSTS_PER_DAY) {
            throw new ApiException(SocialErrorKind.POST_DAILY_LIMIT, Map.of("limit", POSTS_PER_DAY));
        }
    }

    /** Whether the member may attach an image now; the composer greys its photo tool otherwise. */
    public boolean imagesAllowed(long member) {
        return jdbc.sql("""
                SELECT u.created_at < now() - interval '1 day'
                    AND (SELECT count(*) FROM social_media WHERE owner_id = u.id AND created_at > now() - interval '1 day') < ?
                FROM users u WHERE u.id = ?
                """).params(IMAGES_PER_DAY, member).query(Boolean.class).optional().orElse(false);
    }

    public void requireImageQuota(long member) {
        boolean seasoned = jdbc.sql("SELECT created_at < now() - interval '1 day' FROM users WHERE id = ?")
                .param(member).query(Boolean.class).optional().orElse(false);

        if (!seasoned) {
            throw new ApiException(SocialErrorKind.IMAGES_NOT_YET_ALLOWED);
        }

        if (!imagesAllowed(member)) {
            throw new ApiException(SocialErrorKind.IMAGE_DAILY_LIMIT, Map.of("limit", IMAGES_PER_DAY));
        }
    }
}
