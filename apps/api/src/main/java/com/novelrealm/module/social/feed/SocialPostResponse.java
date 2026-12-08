package com.novelrealm.module.social.feed;

import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import com.novelrealm.module.passage.quotecard.QuoteCardResponse;

/**
 * A post as one viewer may see it. The book is always shown; the content is null while the post is veiled for the
 * viewer, and the veil then gives the shape the content would take, never the content itself. {@code spoiler} says its
 * author declared it a spoiler, or that its quote is one, which the clients still veil with one tap once it is open; its
 * default lets a client built before it read a post.
 */
public record SocialPostResponse(long id, SocialPostKind kind, SocialActorResponse author, Instant publishedAt,
        @Nullable PostBookResponse book, boolean spoilerHidden, @Nullable PostContentResponse content,
        @Nullable PostVeilResponse veil, boolean mine, boolean takenDown, boolean reacted, long reactionCount,
        long replyCount, @Schema(defaultValue = "false") boolean spoiler) {

    public record SocialActorResponse(long id, String pseudo, @Nullable String avatarUrl) {}

    /**
     * The novel a post hangs on, its author, and the chapter that veils it from the readers behind; the chapter's
     * title, which may give away what happens there, only once the post is open.
     */
    public record PostBookResponse(long novelId, String title, @Nullable String coverImageUrl, @Nullable Long chapterId,
            @Nullable Integer chapterNumber, @Nullable String chapterTitle, @Nullable String author) {}

    /**
     * The author's words, the quote or the review the post is about, read live, and its images in order. {@code card}
     * is the card the author designed for the quote, read live too, null while they designed none.
     */
    public record PostContentResponse(@Nullable String text, @Nullable String quotedText, @Nullable String reviewText,
            @Nullable Integer rating, @Nullable Long quoteId, @Nullable Long reviewId, List<PostMediaResponse> media,
            @Nullable QuoteCardResponse card) {}

    public record PostMediaResponse(String url, int width, int height, int colour, @Nullable String alt) {}

    /** The room a veiled post keeps: its attachment's kind, ratio and dominant colour. */
    public record PostVeilResponse(PostShape shape, @Nullable Float ratio, @Nullable Integer colour) {}

    public enum PostShape { TEXT, QUOTE, IMAGES }
}
