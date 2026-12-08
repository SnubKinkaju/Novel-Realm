package com.novelrealm.module.messaging.settings;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.messaging.access.MessagingAccessService;

@RestController
@RequestMapping("/api/messaging/settings")
class MessagingSettingsController {

    private final MessagingSettingsService settings;
    private final MessagingAccessService access;

    MessagingSettingsController(MessagingSettingsService settings, MessagingAccessService access) {
        this.settings = settings;
        this.access = access;
    }

    @GetMapping
    MessagingSettingsResponse settings(Authentication auth) {
        return settings.get(access.viewer(auth.getName()));
    }

    @PatchMapping
    MessagingSettingsResponse update(@RequestBody MessagingSettingsRequest request, Authentication auth) {
        return settings.update(access.viewer(auth.getName()), request);
    }
}
