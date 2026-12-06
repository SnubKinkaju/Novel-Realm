package com.novelrealm.module.reading.libraryresume;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LibraryResumeController {
    private final LibraryResumeService service;

    LibraryResumeController(LibraryResumeService service) {
        this.service = service;
    }

    @GetMapping("/api/progress/resume")
    List<LibraryResumeService.LibraryResumeResponse> recent(
            @RequestParam(defaultValue = "LIBRARY") LibraryResumeService.ResumeScopeType scope,
            @RequestParam(defaultValue = "6") int limit, Authentication auth) {
        return service.recent(auth.getName(), scope, limit);
    }
}
