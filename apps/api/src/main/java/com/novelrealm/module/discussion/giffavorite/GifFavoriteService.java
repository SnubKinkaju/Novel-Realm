package com.novelrealm.module.discussion.giffavorite;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.AccountDeletedEvent;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.GifUrlValidator;
import com.novelrealm.platform.web.ApiException;

/**
 * The favourite GIFs of the members, kept whole so that a favourite the search no longer returns still shows. Each
 * write is idempotent, the app replaying the ones it made offline: adding a favourite again keeps its place, removing
 * a missing one does nothing. A member keeps at most {@value #MAX_FAVORITES} of them.
 */
@Service
class GifFavoriteService {

    static final int MAX_FAVORITES = 200;

    private static final String COLUMNS = "gif_id, url, preview_url, width, height, title, added_at";

    private final JdbcClient jdbc;
    private final UserDirectoryService userDirectory;

    GifFavoriteService(JdbcClient jdbc, UserDirectoryService userDirectory) {
        this.jdbc = jdbc;
        this.userDirectory = userDirectory;
    }

    @EventListener
    @Transactional
    void onAccountDeleted(AccountDeletedEvent event) {
        jdbc.sql("DELETE FROM gif_favorite WHERE user_id = ?").param(event.userId()).update();
    }

    /** The member's favourites, the most recent first. */
    @Transactional(readOnly = true)
    List<GifFavoriteResponse> list(String email) {
        return favoritesOf(userDirectory.requireIdByEmail(email));
    }

    /**
     * Adds the GIF to the member's favourites, or updates the one of that id, which keeps its place.
     *
     * @throws ApiException when the member already has {@value #MAX_FAVORITES} other favourites
     */
    @Transactional
    GifFavoriteResponse add(String email, String gifId, GifFavoriteRequest gif) {
        if (!gif.id().equals(gifId)) {
            throw new ApiException(DiscussionErrorKind.GIF_FAVORITE_INVALID);
        }

        Long userId = lockedMember(email);
        GifFavoriteRequest checked = checked(gif);

        if (!idsOf(userId).contains(gifId) && countOf(userId) >= MAX_FAVORITES) {
            throw new ApiException(DiscussionErrorKind.GIF_FAVORITE_LIMIT, Map.of("max", MAX_FAVORITES));
        }

        return jdbc.sql("""
                INSERT INTO gif_favorite (user_id, gif_id, url, preview_url, width, height, title, added_at)
                VALUES (:user, :id, :url, :preview, :width, :height, :title, :at)
                ON CONFLICT (user_id, gif_id) DO UPDATE SET
                    url = excluded.url, preview_url = excluded.preview_url, width = excluded.width,
                    height = excluded.height, title = excluded.title
                RETURNING\s""" + COLUMNS)
                .paramSource(insertParameters(userId, checked, Instant.now()))
                .query(GifFavoriteService::favoriteOf)
                .single();
    }

    @Transactional
    void remove(String email, String gifId) {
        jdbc.sql("DELETE FROM gif_favorite WHERE user_id = ? AND gif_id = ?")
                .params(userDirectory.requireIdByEmail(email), gifId)
                .update();
    }

    /**
     * Adds the favourites a device kept on its own, in their order, the first the most recent. The GIFs the member
     * already has keep their place, so that sending the same list again changes nothing.
     *
     * @return every favourite of the member afterwards, the most recent first
     * @throws ApiException when the new ones would take the member past {@value #MAX_FAVORITES}
     */
    @Transactional
    List<GifFavoriteResponse> importAll(String email, GifFavoriteImportRequest request) {
        Long userId = lockedMember(email);
        Set<String> held = idsOf(userId);
        Map<String, GifFavoriteRequest> added = new LinkedHashMap<>();

        for (GifFavoriteRequest gif : request.gifs()) {
            if (!held.contains(gif.id())) {
                added.putIfAbsent(gif.id(), checked(gif));
            }
        }

        if (held.size() + added.size() > MAX_FAVORITES) {
            throw new ApiException(DiscussionErrorKind.GIF_FAVORITE_LIMIT, Map.of("max", MAX_FAVORITES));
        }

        // The first of the list is the most recent: each next one is a millisecond older.
        Instant newest = Instant.now();
        int rank = 0;

        for (GifFavoriteRequest gif : added.values()) {
            jdbc.sql("""
                    INSERT INTO gif_favorite (user_id, gif_id, url, preview_url, width, height, title, added_at)
                    VALUES (:user, :id, :url, :preview, :width, :height, :title, :at)
                    ON CONFLICT (user_id, gif_id) DO NOTHING
                    """)
                    .paramSource(insertParameters(userId, gif, newest.minus(rank, ChronoUnit.MILLIS)))
                    .update();
            rank++;
        }

        return favoritesOf(userId);
    }

    // Two writes of one member at once would each see room for one more favourite: the second waits for the first.
    private Long lockedMember(String email) {
        Long userId = userDirectory.requireIdByEmail(email);

        userDirectory.lockWriter(userId);

        return userId;
    }

    private List<GifFavoriteResponse> favoritesOf(Long userId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM gif_favorite WHERE user_id = ? ORDER BY added_at DESC, gif_id")
                .param(userId)
                .query(GifFavoriteService::favoriteOf)
                .list();
    }

    private Set<String> idsOf(Long userId) {
        return Set.copyOf(jdbc.sql("SELECT gif_id FROM gif_favorite WHERE user_id = ?")
                .param(userId)
                .query(String.class)
                .list());
    }

    private long countOf(Long userId) {
        return jdbc.sql("SELECT count(*) FROM gif_favorite WHERE user_id = ?")
                .param(userId)
                .query(Long.class)
                .single();
    }

    /** The URLs are stored and loaded by the member's phones: only the provider's are accepted. */
    private static GifFavoriteRequest checked(GifFavoriteRequest gif) {
        String url = GifUrlValidator.requireProviderUrl(gif.url())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.GIF_URL_INVALID));
        String previewUrl = GifUrlValidator.requireProviderUrl(gif.previewUrl())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.GIF_URL_INVALID));

        return new GifFavoriteRequest(gif.id(), url, previewUrl, gif.width(), gif.height(), gif.title());
    }

    private static MapSqlParameterSource insertParameters(Long userId, GifFavoriteRequest gif, Instant at) {
        return new MapSqlParameterSource()
                .addValue("user", userId)
                .addValue("id", gif.id())
                .addValue("url", gif.url())
                .addValue("preview", gif.previewUrl())
                .addValue("width", gif.width())
                .addValue("height", gif.height())
                .addValue("title", gif.title(), Types.VARCHAR)
                .addValue("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC));
    }

    private static GifFavoriteResponse favoriteOf(ResultSet row, int index) throws SQLException {
        return new GifFavoriteResponse(
                row.getString("gif_id"),
                row.getString("url"),
                row.getString("preview_url"),
                row.getInt("width"),
                row.getInt("height"),
                row.getString("title"),
                row.getObject("added_at", OffsetDateTime.class).toInstant());
    }
}
