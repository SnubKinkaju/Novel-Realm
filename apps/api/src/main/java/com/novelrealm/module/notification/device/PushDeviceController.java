package com.novelrealm.module.notification.device;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The devices of the signed-in user that receive their notifications. Removal is a POST with the token in its body:
 * the token never travels in a URL, which logs keep.
 */
@RestController
@RequestMapping("/api/me/devices")
class PushDeviceController {

    private final PushDeviceService deviceService;

    PushDeviceController(PushDeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void register(@Valid @RequestBody PushDeviceRequest request, Authentication authentication) {
        deviceService.register(authentication.getName(), request);
    }

    @PostMapping("/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@Valid @RequestBody PushDeviceRemovalRequest request, Authentication authentication) {
        deviceService.remove(authentication.getName(), request.token());
    }
}
