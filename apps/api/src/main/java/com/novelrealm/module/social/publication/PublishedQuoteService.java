package com.novelrealm.module.social.publication;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.passage.quote.QuoteAnchorResponse;
import com.novelrealm.module.passage.quote.QuoteService;
import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.feed.SocialFeedService;

@Service
class PublishedQuoteService {

    private final SocialAccessService access;
    private final SocialFeedService feed;
    private final QuoteService quotes;

    PublishedQuoteService(SocialAccessService access, SocialFeedService feed, QuoteService quotes) {
        this.access = access;
        this.feed = feed;
        this.quotes = quotes;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    QuoteAnchorResponse anchor(String email, long postId, boolean reveal) {
        var post = feed.post(access.viewer(email), postId, reveal);
        var content = post.content();

        if (content == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Révélez cette publication pour ouvrir le passage.");
        }

        if (content.quoteId() == null) {
            throw SocialAccessService.unavailable();
        }

        return quotes.resolveAnchor(post.author().id(), content.quoteId());
    }
}
