package com.novelrealm.module.ingestion.job;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse;

/**
 * The admin endpoints of the ingestion, for the administrators of {@code app.admin-emails}. They sit under
 * {@code /api/} so that an unauthenticated call gets the plain 401 of the API. The work runs in the background: the
 * requests answer 202 at once. See docs/features/ingestion.md.
 */
@RestController
@RequestMapping("/api/admin/ingestion")
class AdminIngestionController {

    private final AdminAccessService adminAccess;
    private final AdminIngestionService ingestionService;

    AdminIngestionController(AdminAccessService adminAccess, AdminIngestionService ingestionService) {
        this.adminAccess = adminAccess;
        this.ingestionService = ingestionService;
    }

    /** Imports or completes one novel now, without waiting for the schedule; 503 when the queue is full. */
    @PostMapping("/novels/{slug}")
    @ApiResponse(responseCode = "202", description = "Queued", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "503", description = "The queue is full", useReturnTypeSchema = true)
    ResponseEntity<IngestionJobResponse> importNovel(@PathVariable String slug, Authentication authentication) {
        adminAccess.require(authentication);
        IngestionJobResponse response = ingestionService.queueImport(slug);
        HttpStatus status = response.accepted() ? HttpStatus.ACCEPTED : HttpStatus.SERVICE_UNAVAILABLE;

        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/status")
    IngestionStatusResponse status(Authentication authentication) {
        adminAccess.require(authentication);

        return ingestionService.status();
    }

    /** Starts a full run, discovery then maintenance, now; 503 when the queue is full. */
    @PostMapping("/sync")
    @ApiResponse(responseCode = "202", description = "Queued", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "503", description = "The queue is full", useReturnTypeSchema = true)
    ResponseEntity<IngestionJobResponse> triggerSync(Authentication authentication) {
        adminAccess.require(authentication);
        IngestionJobResponse response = ingestionService.startFullSync();
        HttpStatus status = response.accepted() ? HttpStatus.ACCEPTED : HttpStatus.SERVICE_UNAVAILABLE;

        return ResponseEntity.status(status).body(response);
    }
}
