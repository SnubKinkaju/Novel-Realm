package com.novelrealm.module.passage.comment;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.discussion.mention.MentionSuggestionResponse;

@RestController
class PassageMentionController {

    private final PassageParticipantService participantService;

    PassageMentionController(PassageParticipantService participantService) {
        this.participantService = participantService;
    }

    @GetMapping("/api/chapters/{chapterId}/passages/{block}/mention-suggestions")
    ResponseEntity<List<MentionSuggestionResponse>> suggest(
            @PathVariable Long chapterId,
            @PathVariable("block") int blockIndex,
            @RequestParam(name = "q", required = false) @Nullable String query,
            @RequestParam(name = "replyTo", required = false) @Nullable Long replyToId,
            Authentication authentication) {
        return ResponseEntity.ok(
                participantService.suggest(authentication.getName(), chapterId, blockIndex, query, replyToId));
    }
}
