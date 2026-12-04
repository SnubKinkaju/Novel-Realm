package com.novelrealm.module.library.entry;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The library of the signed-in reader: the user always comes from the authentication, never from the URL. */
@RestController
@RequestMapping("/api/library")
class LibraryEntryController {

    private final LibraryEntryService libraryEntryService;

    LibraryEntryController(LibraryEntryService libraryEntryService) {
        this.libraryEntryService = libraryEntryService;
    }

    @GetMapping
    List<LibraryEntryResponse> list(Authentication authentication) {
        return libraryEntryService.listForUser(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    LibraryEntryResponse add(@Valid @RequestBody AddLibraryEntryRequest request, Authentication authentication) {
        return libraryEntryService.add(authentication.getName(), request);
    }

    @PatchMapping("/{novelId}")
    LibraryEntryResponse updateStatus(
            @PathVariable Long novelId,
            @Valid @RequestBody UpdateLibraryStatusRequest request,
            Authentication authentication) {
        return libraryEntryService.updateStatus(authentication.getName(), novelId, request.status());
    }

    @DeleteMapping("/{novelId}")
    ResponseEntity<Void> remove(@PathVariable Long novelId, Authentication authentication) {
        libraryEntryService.remove(authentication.getName(), novelId);

        return ResponseEntity.noContent().build();
    }
}
