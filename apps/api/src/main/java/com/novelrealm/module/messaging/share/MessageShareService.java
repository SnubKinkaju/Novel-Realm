package com.novelrealm.module.messaging.share;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.messaging.access.MessagingAccessService;
import com.novelrealm.module.messaging.composition.MessageKind;
import com.novelrealm.module.messaging.projection.MemberProjectionClient;
import com.novelrealm.module.passage.quote.QuoteAnchorResponse;
import com.novelrealm.module.passage.quote.QuoteService;
import com.novelrealm.module.social.feed.SocialFeedService;

@Service
public class MessageShareService {

    private final NovelCatalogService novels;
    private final ChapterCatalogService chapters;
    private final QuoteService quotes;
    private final MemberProjectionClient projections;
    private final JdbcClient jdbc;
    private final SocialFeedService feed;

    MessageShareService(NovelCatalogService novels, ChapterCatalogService chapters, QuoteService quotes,
            MemberProjectionClient projections, JdbcClient jdbc, SocialFeedService feed) {
        this.novels = novels;
        this.chapters = chapters;
        this.quotes = quotes;
        this.projections = projections;
        this.jdbc = jdbc;
        this.feed = feed;
    }

    /**
     * The card a message keeps of a novel, a chapter or a quote. A post keeps none, since every reader of the message
     * reads it live with their own rights: its sender must only be able to see it now.
     */
    public @Nullable MessageShareResponse capture(long sender, MessageKind kind, long objectId) {
        if (kind == MessageKind.POST) {
            var post = feed.posts(sender, List.of(objectId), true).get(objectId);

            if (post == null || post.takenDown()) {
                throw MessagingAccessService.unavailable();
            }

            return null;
        }

        if (kind == MessageKind.NOVEL) {
            var novel = novels.requireNovel(objectId);

            return new MessageShareResponse(novel.id(), novel.title(), novel.coverImageUrl(), null, null, null, null, null, false,
                    false);
        }

        var anchor = kind == MessageKind.QUOTE ? quotes.resolveAnchor(sender, objectId) : null;
        var chapter = chapters.requireChapter(anchor == null ? objectId : anchor.chapterId());
        var novel = novels.requireNovel(chapter.novelId());
        String excerpt = anchor == null ? null : projections.quote(novel.id(), objectId);

        return new MessageShareResponse(novel.id(), novel.title(), novel.coverImageUrl(), chapter.id(), chapter.chapterNumber(),
                anchor == null ? null : objectId, anchor != null && anchor.alive() ? anchor.blockIndex() : null, excerpt, false,
                false);
    }

    public QuoteAnchorResponse anchor(long owner, @Nullable MessageShareResponse share) {
        if (share != null && share.spoilerHidden()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Révélez la citation pour ouvrir le passage.");
        }

        if (share == null || share.quoteId() == null) {
            throw MessagingAccessService.unavailable();
        }

        return quotes.resolveAnchor(owner, share.quoteId());
    }

    /** A shared chapter or quote passes the spoiler gate of the database, {@code spoiler_open}, as a post does. */
    public @Nullable MessageShareResponse visible(long viewer, long sender, @Nullable MessageShareResponse share, boolean reveal) {
        if (share == null || share.chapterId() == null) {
            return share;
        }

        var gate = jdbc.sql("""
                SELECT coalesce(q.is_spoiler, false) AS marked,
                    spoiler_open(:viewer, :sender, :chapter, coalesce(q.is_spoiler, false)) AS open
                FROM (SELECT 1) one LEFT JOIN passage_annotation q ON q.id = :quote AND q.kind = 'QUOTE'
                """).param("viewer", viewer).param("sender", sender).param("chapter", share.chapterId())
                .param("quote", share.quoteId()).query((row, index) -> new Gate(row.getBoolean("marked"), row.getBoolean("open")))
                .single();
        var marked = share.marked(gate.marked());

        return reveal || gate.open() ? marked : marked.concealed();
    }

    /**
     * The posts the messages share, by message, as the viewer may see them now. A post passes the Fil's own gate,
     * {@code spoiler_open}, never veiled for the sender of the message, nor once the viewer asked to reveal it.
     */
    public Map<Long, MessagePostResponse> posts(long viewer, List<PostShare> requested) {
        var result = new HashMap<Long, MessagePostResponse>();

        for (boolean reveal : new boolean[] {false, true}) {
            var batch = requested.stream().filter(share -> share.reveal() == reveal).toList();
            var seen = feed.posts(viewer, batch.stream().map(PostShare::postId).distinct().toList(), reveal);

            batch.forEach(share -> result.put(share.messageId(), MessagePostResponse.of(share.postId(), seen.get(share.postId()))));
        }

        return result;
    }

    /** A message that shares a post, and whether its viewer sees the post unveiled whatever their progress. */
    public record PostShare(long messageId, long postId, boolean reveal) {}

    private record Gate(boolean marked, boolean open) {}
}
