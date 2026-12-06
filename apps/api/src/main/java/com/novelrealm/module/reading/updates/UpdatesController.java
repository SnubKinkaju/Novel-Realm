package com.novelrealm.module.reading.updates;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/updates")
class UpdatesController {

    private final UpdatesService updatesService;

    UpdatesController(UpdatesService updatesService) {
        this.updatesService = updatesService;
    }

    @GetMapping
    List<UpdateEntryResponse> list(Authentication authentication) {
        return updatesService.recentUpdates(authentication.getName());
    }
}
