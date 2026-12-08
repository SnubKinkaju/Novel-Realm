package com.novelrealm.module.reading.progress;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/progress")
class ChapterProgressController {

    private final ChapterProgressService progressService;

    ChapterProgressController(ChapterProgressService progressService) {
        this.progressService = progressService;
    }

    @PutMapping("/chapters/{chapterId}")
    ResponseEntity<ChapterProgressResponse> setRead(
            @PathVariable Long chapterId,
            @Valid @RequestBody MarkChapterReadRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(progressService.setRead(authentication.getName(), chapterId, request.read()));
    }

    @PutMapping("/chapters/batch")
    ResponseEntity<List<ChapterProgressResponse>> setReadBatch(
            @Valid @RequestBody BatchMarkChaptersReadRequest request, Authentication authentication) {
        return ResponseEntity.ok(progressService.setReadBatch(authentication.getName(), request));
    }

    @GetMapping("/novels/{novelId}")
    ResponseEntity<List<ChapterProgressResponse>> novelProgress(
            @PathVariable Long novelId, Authentication authentication) {
        return ResponseEntity.ok(progressService.getNovelProgress(authentication.getName(), novelId));
    }

    @PutMapping("/chapters/{chapterId}/position")
    ResponseEntity<ChapterProgressResponse> savePosition(
            @PathVariable Long chapterId,
            @Valid @RequestBody SaveChapterPositionRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                progressService.savePosition(authentication.getName(), chapterId, request.percent()));
    }

    @PutMapping("/chapters/{chapterId}/open")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void open(@PathVariable Long chapterId, Authentication authentication) {
        progressService.open(authentication.getName(), chapterId);
    }

    @PutMapping("/chapters/{chapterId}/finish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void finish(@PathVariable Long chapterId, Authentication authentication) {
        progressService.finish(authentication.getName(), chapterId);
    }

    /** The chapters and the read chapters of every novel: the client derives the remaining ones. */
    @GetMapping("/summary")
    ResponseEntity<List<NovelProgressSummaryResponse>> summary(Authentication authentication) {
        return ResponseEntity.ok(progressService.getSummary(authentication.getName()));
    }
}
