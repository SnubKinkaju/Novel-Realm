package com.novelrealm.module.reading.history;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.platform.web.PageResponse;

@RestController
@RequestMapping("/api/history")
class HistoryController {

    private final HistoryService historyService;

    HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    ResponseEntity<PageResponse<HistoryEntryResponse>> list(
            @ModelAttribute HistoryPageRequest request, Authentication authentication) {
        return ResponseEntity.ok(PageResponse.from(historyService.getHistory(authentication.getName(), request)));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearAll(Authentication authentication) {
        historyService.clearAll(authentication.getName());
    }

    @DeleteMapping("/novels/{novelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearNovel(@PathVariable Long novelId, Authentication authentication) {
        historyService.clearNovel(authentication.getName(), novelId);
    }
}
