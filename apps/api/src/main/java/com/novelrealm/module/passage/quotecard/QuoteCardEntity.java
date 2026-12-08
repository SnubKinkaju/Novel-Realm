package com.novelrealm.module.passage.quotecard;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/** The card of one quote: its design as JSON, and the photo it draws on. */
@Entity
@Table(name = "quote_card")
class QuoteCardEntity {

    @Id
    @Column(name = "quote_id")
    private Long quoteId;

    @Column(name = "design", nullable = false)
    private String design;

    @Column(name = "photo_url", length = 512)
    private @Nullable String photoUrl;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuoteCardEntity() {
        this.quoteId = 0L;
        this.design = "";
        this.updatedAt = Instant.EPOCH;
    }

    QuoteCardEntity(Long quoteId) {
        this.quoteId = quoteId;
        this.design = "";
        this.updatedAt = Instant.now();
    }

    /** Takes the new design; a card back on the cover lets its photo go, and the path of the file to delete returns. */
    @Nullable String redesign(String json, boolean onPhoto) {
        String dropped = onPhoto ? null : photoUrl;

        design = json;
        updatedAt = Instant.now();

        if (!onPhoto) {
            photoUrl = null;
        }

        return dropped;
    }

    /** Takes the new photo, and returns the path of the one it replaces. */
    @Nullable String rephotograph(String url) {
        String previous = photoUrl;

        photoUrl = url;
        updatedAt = Instant.now();

        return previous;
    }

    @Nullable String getPhotoUrl() {
        return photoUrl;
    }

    @Nullable QuoteCardResponse response() {
        return QuoteCardResponse.read(design, photoUrl, updatedAt);
    }

    Long getQuoteId() {
        return quoteId;
    }
}
