package com.novelrealm.module.library.batch;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.novelrealm.platform.web.SelectionConflictException.SelectionConflictResponse;

import java.util.List;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.novelrealm.module.library.filing.LibraryItemResponse;

@RestController
@RequestMapping("/api/library/batch")
class LibraryBatchController {
    private final LibraryBatchService service;

    LibraryBatchController(LibraryBatchService service) {
        this.service = service;
    }

    @PutMapping("/categories")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    List<LibraryItemResponse> file(@Valid @RequestBody LibraryBatchRequest body, Authentication auth) {
        return service.file(auth.getName(), body);
    }

    @PutMapping("/removals")
    @ApiResponse(responseCode = "204", description = "Applied")
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@Valid @RequestBody LibraryBatchRequest.RemovalRequest body, Authentication auth) {
        service.remove(auth.getName(), body.entries());
    }
}
