package com.novelrealm.module.passage.annotation;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Something a reader attaches to a passage of a chapter: a quote, a reaction or a comment. They share one table
 * because they share the anchor, a block index and the hash of its text: the index alone shifts when a chapter is
 * ingested again with one block more, the hash finds the block elsewhere or tells that it is gone.
 *
 * <p>The quoted text is frozen when it is captured, so that a quote stays readable after its chapter changed.
 */
@Entity
@Table(name = "passage_annotation")
public class PassageAnnotationEntity {

    public static final int MAX_QUOTED_LENGTH = 500;

    /** Half of a chapter comment: these messages show in a panel hooked to one line of the text. */
    public static final int MAX_BODY_LENGTH = 1_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chapter_id", nullable = false)
    private Long chapterId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "block_index", nullable = false)
    private int blockIndex;

    @Column(name = "text_hash", nullable = false, length = 32)
    private String textHash;

    @Column(name = "start_offset", nullable = false)
    private int startOffset;

    @Column(name = "end_offset", nullable = false)
    private int endOffset;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PassageAnnotationKind kind;

    @Column(name = "quoted_text", columnDefinition = "TEXT")
    private String quotedText;

    @Column(length = 16)
    private String emoji;

    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(name = "is_private", nullable = false)
    private boolean isPrivate = true;

    @Column(name = "is_spoiler", nullable = false)
    private boolean isSpoiler;

    @Column(name = "gif_url", length = 500)
    private String gifUrl;

    @Column(name = "gif_preview_url", length = 500)
    private String gifPreviewUrl;

    /** The root comment of the thread, or null when this one opens it: threads are one level deep. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private PassageAnnotationEntity parent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PassageAnnotationEntity() {
    }

    /** A private quote of a selection inside the anchored block. */
    public static PassageAnnotationEntity quote(Long userId, Anchor anchor, Quotation quotation) {
        PassageAnnotationEntity annotation = anchored(PassageAnnotationKind.QUOTE, userId, anchor);
        annotation.startOffset = quotation.startOffset();
        annotation.endOffset = quotation.endOffset();
        annotation.quotedText = quotation.text();

        return annotation;
    }

    /** A public comment on the whole anchored block, or a reply to the root comment {@code parent}. */
    public static PassageAnnotationEntity comment(
            Long userId, Anchor anchor, PassageAnnotationEntity parent, String body) {
        PassageAnnotationEntity annotation = anchored(PassageAnnotationKind.COMMENT, userId, anchor);
        annotation.parent = parent;
        annotation.body = body;
        annotation.isPrivate = false;

        return annotation;
    }

    /** An emoji on a block, public since it feeds the counts of the margin. */
    public static PassageAnnotationEntity reaction(Long userId, Anchor anchor, String emoji) {
        PassageAnnotationEntity annotation = anchored(PassageAnnotationKind.REACTION, userId, anchor);
        annotation.emoji = emoji;
        annotation.isPrivate = false;

        return annotation;
    }

    private static PassageAnnotationEntity anchored(PassageAnnotationKind kind, Long userId, Anchor anchor) {
        PassageAnnotationEntity annotation = new PassageAnnotationEntity();
        annotation.kind = kind;
        annotation.userId = userId;
        annotation.chapterId = anchor.chapterId();
        annotation.blockIndex = anchor.blockIndex();
        annotation.textHash = anchor.textHash();

        return annotation;
    }

    public void hideAsSpoiler() {
        this.isSpoiler = true;
    }

    public void attachGif(String gifUrl, String gifPreviewUrl) {
        this.gifUrl = gifUrl;
        this.gifPreviewUrl = gifPreviewUrl;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Anchor anchor() {
        return new Anchor(chapterId, blockIndex, textHash);
    }

    public Long getId() {
        return id;
    }

    public Long getChapterId() {
        return chapterId;
    }

    public Long getUserId() {
        return userId;
    }

    public int getBlockIndex() {
        return blockIndex;
    }

    public String getTextHash() {
        return textHash;
    }

    public int getEndOffset() {
        return endOffset;
    }

    public PassageAnnotationKind getKind() {
        return kind;
    }

    public String getQuotedText() {
        return quotedText;
    }

    public String getEmoji() {
        return emoji;
    }

    public String getBody() {
        return body;
    }

    public boolean isSpoiler() {
        return isSpoiler;
    }

    public String getGifUrl() {
        return gifUrl;
    }

    public String getGifPreviewUrl() {
        return gifPreviewUrl;
    }

    public PassageAnnotationEntity getParent() {
        return parent;
    }

    public boolean isRoot() {
        return parent == null;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Where an annotation hangs in a chapter: a block, by its index when written and the hash of its text. */
    public record Anchor(Long chapterId, int blockIndex, String textHash) {
    }

    /** The selection a quote keeps inside its block: its bounds, start included and end excluded, and its text. */
    public record Quotation(int startOffset, int endOffset, String text) {
    }
}
