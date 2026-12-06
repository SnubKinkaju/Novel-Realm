package com.novelrealm.module.library.ordering;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import com.novelrealm.platform.web.SelectionConflictException.SelectionConflictResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
class ShelfOrderController {
    private final ShelfOrderService service;

    ShelfOrderController(ShelfOrderService service) {
        this.service = service;
    }

    record ShelfVersionRequest(@NotNull String expectedShelfVersion) {}

    @GetMapping("/summary")
    ShelfSummaryResponse summary(Authentication auth) {
        return service.summary(auth.getName());
    }

    @PutMapping("/order")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    ShelfSummaryResponse reorder(@Valid @RequestBody ShelfOrderRequest body, Authentication auth) {
        return service.reorder(auth.getName(), body);
    }

    @PutMapping("/by-name")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Selection changed",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = SelectionConflictResponse.class)))
    ShelfSummaryResponse.ShelfRowResponse byName(@RequestParam String name, @Valid @RequestBody ShelfVersionRequest body,
                                                Authentication auth) {
        return service.byName(auth.getName(), name, body.expectedShelfVersion());
    }
}
