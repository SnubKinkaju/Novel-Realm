package com.novelrealm.module.discussion.live;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.novelrealm.platform.stream.EventStreamService;

/**
 * The discussion of a chapter as server-sent events, while a reader has it on screen: an event {@code discussion}
 * after each message posted, edited or deleted under the chapter or on one of its passages, and after each reaction or
 * vote on one, a comment {@code :ping} every 25 seconds, and the end of the stream after 30 minutes, when the client
 * reconnects. A chapter that does not exist answers 404 without a body.
 */
@RestController
@RequestMapping("/api/chapters")
class ChapterLiveController {

    private final ChapterLiveService liveService;

    ChapterLiveController(ChapterLiveService liveService) {
        this.liveService = liveService;
    }

    @GetMapping(path = "/{chapterId}/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ApiResponse(
            responseCode = "200",
            description = "Events named discussion, whose data is this body",
            content = @Content(
                    mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(implementation = ChapterLiveResponse.class)))
    @ApiResponse(responseCode = "404", description = "The chapter does not exist", content = @Content)
    ResponseEntity<SseEmitter> live(@PathVariable Long chapterId) {
        return liveService.open(chapterId)
                .map(EventStreamService::response)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
