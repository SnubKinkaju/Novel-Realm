package com.novelrealm.module.sync.batch;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.sync.exchange.SyncRequest;
import com.novelrealm.module.sync.exchange.SyncResponse;

@RestController
@RequestMapping("/api/sync")
class SyncController {

    private final SyncService syncService;

    SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    /** Pushes the batch and pulls the next page in one round trip; see {@link SyncRequest} and {@link SyncResponse}. */
    @PostMapping
    SyncResponse sync(@Valid @RequestBody SyncRequest request, Authentication authentication) {
        return syncService.sync(authentication.getName(), request);
    }
}
