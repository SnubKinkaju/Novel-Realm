package com.novelrealm.module.passage.quote;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.novelrealm.platform.web.PageResponse;

/** The quotes of the signed-in reader: no user id travels in a path, so nobody reads the collection of another. */
@RestController
@RequestMapping("/api")
class QuoteController {

    private final QuoteService quoteService;
    private final QuoteCollectionService collectionService;

    QuoteController(QuoteService quoteService, QuoteCollectionService collectionService) {
        this.quoteService = quoteService;
        this.collectionService = collectionService;
    }

    @PostMapping("/chapters/{chapterId}/quotes")
    ResponseEntity<QuoteResponse> create(
            @PathVariable Long chapterId,
            @Valid @RequestBody CreateQuoteRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteService.create(authentication.getName(), chapterId, request));
    }

    @GetMapping("/me/quotes")
    ResponseEntity<PageResponse<QuoteResponse>> list(
            @ModelAttribute QuoteListRequest request, Authentication authentication) {
        return ResponseEntity.ok(PageResponse.from(collectionService.list(authentication.getName(), request)));
    }

    @GetMapping("/me/quotes/counts")
    ResponseEntity<List<NovelQuoteCountResponse>> counts(Authentication authentication) {
        return ResponseEntity.ok(collectionService.countsByNovel(authentication.getName()));
    }

    @GetMapping("/quotes/{quoteId}/anchor")
    ResponseEntity<QuoteAnchorResponse> anchor(@PathVariable Long quoteId, Authentication authentication) {
        return ResponseEntity.ok(quoteService.resolveAnchor(authentication.getName(), quoteId));
    }

    @DeleteMapping("/quotes/{quoteId}")
    ResponseEntity<Void> delete(@PathVariable Long quoteId, Authentication authentication) {
        quoteService.delete(authentication.getName(), quoteId);

        return ResponseEntity.noContent().build();
    }
}
