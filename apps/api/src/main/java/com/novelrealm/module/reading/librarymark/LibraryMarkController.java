package com.novelrealm.module.reading.librarymark;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.novelrealm.platform.web.SelectionConflictException.SelectionConflictResponse;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/progress/novels/mark-read")
class LibraryMarkController {
    private final LibraryMarkService service;

    LibraryMarkController(LibraryMarkService service) {
        this.service = service;
    }

    record LibraryMarkSelectionRequest(@NotEmpty @Size(max=100) List<@NotNull @Positive Long> novelIds) {}
    record LibraryMarkApplyRequest(@NotEmpty @Size(max=100) List<@NotNull @Positive Long> novelIds, @NotBlank String version) {}

    @PostMapping("/preview")
    LibraryMarkService.LibraryMarkPreviewResponse preview(@Valid @RequestBody LibraryMarkSelectionRequest body, Authentication auth) {
        return service.preview(auth.getName(), body.novelIds());
    }

    @PutMapping
    @ApiResponse(responseCode = "204", description = "Applied")
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void apply(@Valid @RequestBody LibraryMarkApplyRequest body, Authentication auth) {
        service.apply(auth.getName(), body.novelIds(), body.version());
    }
}
