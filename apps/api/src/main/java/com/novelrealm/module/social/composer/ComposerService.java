package com.novelrealm.module.social.composer;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SimplePropertyRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.social.access.PublicationLimitService;
import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.composer.ComposerContextResponse.SuggestedChapter;
import com.novelrealm.module.social.composer.ComposerContextResponse.SuggestedNovel;
import com.novelrealm.module.social.composer.ComposerContextResponse.SuggestedQuote;

@Service
@Transactional(readOnly = true)
class ComposerService {

    static final int NOVELS = 20;

    /** The furthest chapter a member read of a novel, which the anchor sheet offers on each row. */
    private static final String FURTHEST = """
            LEFT JOIN LATERAL (SELECT c.id, c.chapter_number FROM chapter_progress cp JOIN chapters c ON c.id = cp.chapter_id
                WHERE cp.user_id = :viewer AND cp.is_read AND c.novel_id = n.id
                ORDER BY c.chapter_number DESC LIMIT 1) furthest ON true
            """;

    // The mapper query(AnchorNovelResponse.class) uses, typed without the null of a single column.
    private static final RowMapper<AnchorNovelResponse> ANCHOR_NOVELS =
            new SimplePropertyRowMapper<>(AnchorNovelResponse.class);

    private final JdbcClient jdbc;
    private final SocialAccessService access;
    private final PublicationLimitService limits;

    ComposerService(JdbcClient jdbc, SocialAccessService access, PublicationLimitService limits) {
        this.jdbc = jdbc;
        this.access = access;
        this.limits = limits;
    }

    ComposerContextResponse context(String email) {
        long viewer = access.viewer(email);

        return new ComposerContextResponse(limits.termsAccepted(viewer), limits.imagesAllowed(viewer), chapter(viewer),
                quote(viewer), finished(viewer));
    }

    List<AnchorNovelResponse> novels(String email, @Nullable String query) {
        long viewer = access.viewer(email);
        String term = query == null ? "" : query.strip();

        if (term.isEmpty()) {
            return jdbc.sql("""
                    SELECT n.id AS novel_id, n.title, n.author, n.cover_image_url, furthest.id AS chapter_id,
                        furthest.chapter_number
                    FROM novels n
                    """ + FURTHEST + """
                    WHERE EXISTS (SELECT 1 FROM library_entry WHERE user_id = :viewer AND novel_id = n.id)
                       OR furthest.id IS NOT NULL
                    ORDER BY (SELECT max(cp.read_at) FROM chapter_progress cp JOIN chapters c ON c.id = cp.chapter_id
                        WHERE cp.user_id = :viewer AND c.novel_id = n.id) DESC NULLS LAST, n.title
                    LIMIT :limit
                    """).param("viewer", viewer).param("limit", NOVELS).query(ANCHOR_NOVELS).list();
        }

        return jdbc.sql("""
                SELECT n.id AS novel_id, n.title, n.author, n.cover_image_url, furthest.id AS chapter_id, furthest.chapter_number
                FROM novels n
                """ + FURTHEST + """
                WHERE lower(regexp_replace(normalize(n.title, NFD), '[\\u0300-\\u036f]', '', 'g'))
                    LIKE '%' || lower(regexp_replace(normalize(CAST(:term AS text), NFD), '[\\u0300-\\u036f]', '', 'g')) || '%'
                ORDER BY furthest.id IS NULL, n.title LIMIT :limit
                """).param("viewer", viewer).param("term", escape(term)).param("limit", NOVELS)
                .query(ANCHOR_NOVELS).list();
    }

    @Transactional
    void acceptTerms(String email) {
        long viewer = access.viewer(email);
        access.lockMembers(viewer, viewer);
        jdbc.sql("""
                INSERT INTO social_preference(user_id, terms_accepted_at) VALUES (?, now())
                ON CONFLICT (user_id) DO UPDATE SET terms_accepted_at = coalesce(social_preference.terms_accepted_at, now())
                """).param(viewer).update();
    }

    /** A suggestion that led to a post in the last week is not offered again. */
    private @Nullable SuggestedChapter chapter(long viewer) {
        return jdbc.sql("""
                SELECT n.id AS novel_id, n.title AS novel_title, n.cover_image_url, c.id AS chapter_id, c.chapter_number
                FROM chapter_progress cp JOIN chapters c ON c.id = cp.chapter_id JOIN novels n ON n.id = c.novel_id
                WHERE cp.user_id = ? AND cp.is_read AND cp.read_at > now() - interval '48 hours'
                  AND NOT EXISTS (SELECT 1 FROM social_post p WHERE p.author_id = cp.user_id AND p.chapter_id = c.id
                      AND p.published_at > now() - interval '7 days')
                ORDER BY cp.read_at DESC LIMIT 1
                """).param(viewer).query(SuggestedChapter.class).optional().orElse(null);
    }

    private @Nullable SuggestedQuote quote(long viewer) {
        return jdbc.sql("""
                SELECT q.id AS quote_id, n.id AS novel_id, n.title AS novel_title, n.cover_image_url, c.id AS chapter_id,
                    c.chapter_number, c.title AS chapter_title, q.quoted_text
                FROM passage_annotation q JOIN chapters c ON c.id = q.chapter_id JOIN novels n ON n.id = c.novel_id
                WHERE q.user_id = ? AND q.kind = 'QUOTE' AND q.quoted_text IS NOT NULL
                  AND q.created_at > now() - interval '7 days'
                  AND NOT EXISTS (SELECT 1 FROM social_post p WHERE p.quote_id = q.id)
                ORDER BY q.created_at DESC, q.id DESC LIMIT 1
                """).param(viewer).query(SuggestedQuote.class).optional().orElse(null);
    }

    /**
     * A completed novel whose last chapter the member read this week: the last of the edition they follow it through,
     * else of its default edition, a work merged from two sources holding the chapters of both.
     */
    private @Nullable SuggestedNovel finished(long viewer) {
        return jdbc.sql("""
                SELECT n.id AS novel_id, n.title AS novel_title, n.cover_image_url
                FROM novels n JOIN chapters last ON last.novel_id = n.id
                JOIN chapter_progress cp ON cp.chapter_id = last.id AND cp.user_id = ? AND cp.is_read
                WHERE n.status = 'COMPLETED' AND cp.read_at > now() - interval '7 days'
                  AND last.edition_id = coalesce(
                      (SELECT le.edition_id FROM library_entry le WHERE le.user_id = cp.user_id AND le.novel_id = n.id),
                      (SELECT e.id FROM novel_editions e WHERE e.novel_id = n.id
                       ORDER BY e.merged_at ASC NULLS FIRST, e.id LIMIT 1))
                  AND last.chapter_number =
                      (SELECT max(chapter_number) FROM chapters WHERE edition_id = last.edition_id)
                  AND NOT EXISTS (SELECT 1 FROM social_post p WHERE p.author_id = cp.user_id AND p.novel_id = n.id
                      AND p.published_at > now() - interval '7 days')
                ORDER BY cp.read_at DESC LIMIT 1
                """).param(viewer).query(SuggestedNovel.class).optional().orElse(null);
    }

    private static String escape(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
