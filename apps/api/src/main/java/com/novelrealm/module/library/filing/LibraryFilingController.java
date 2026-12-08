package com.novelrealm.module.library.filing;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.novelrealm.platform.web.SelectionConflictException.SelectionConflictResponse;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/library/{novelId}")
class LibraryFilingController {
    private final LibraryFilingService service;

    LibraryFilingController(LibraryFilingService service) {
        this.service = service;
    }

    @GetMapping
    LibraryItemResponse get(@PathVariable long novelId, Authentication auth) {
        return service.get(auth.getName(), novelId);
    }

    @PutMapping
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Choose shelves or reload a stale selection",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    LibraryItemResponse add(@PathVariable long novelId, @Valid @RequestBody FilingRequest body, Authentication auth) {
        return service.file(auth.getName(), novelId, body, true);
    }

    @PutMapping("/categories")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    LibraryItemResponse replace(@PathVariable long novelId, @Valid @RequestBody FilingRequest body, Authentication auth) {
        return service.file(auth.getName(), novelId, body, false);
    }
}
