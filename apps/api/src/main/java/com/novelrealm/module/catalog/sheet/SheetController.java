package com.novelrealm.module.catalog.sheet;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;

/** The sheets the app of a member read on a source: the member comes from the authentication. */
@RestController
@RequestMapping("/api/sheets")
class SheetController {

    private final SheetService sheetService;

    SheetController(SheetService sheetService) {
        this.sheetService = sheetService;
    }

    /** Idempotent and add-only: a report of a known page adds the chapters its edition lacks, with 200. */
    @PostMapping
    @ApiResponse(responseCode = "201", description = "Work and edition created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "Edition known already", useReturnTypeSchema = true)
    ResponseEntity<SheetReportResponse> report(
            @Valid @RequestBody SheetReportRequest request, Authentication authentication) {
        SheetReportResponse report = sheetService.report(authentication.getName(), request);
        HttpStatus status = report.created() ? HttpStatus.CREATED : HttpStatus.OK;

        return ResponseEntity.status(status).body(report);
    }

    /** Which pages of sources are known here; a read, though a POST for its list of pages. */
    @PostMapping("/lookup")
    List<SheetLookupResponse> lookup(@Valid @RequestBody SheetLookupRequest request) {
        return sheetService.lookup(request);
    }
}
