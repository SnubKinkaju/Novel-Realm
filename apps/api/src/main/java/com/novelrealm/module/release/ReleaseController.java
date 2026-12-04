package com.novelrealm.module.release;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The release this server runs, open to everyone: an app too old to sign in must still learn that it has to update.
 * The server knows its version from its deployment, and the APK of that version is attached to the GitHub release of
 * the same tag, which the Release workflow publishes before it deploys.
 */
@RestController
@RequestMapping("/api/releases")
class ReleaseController {

    private final ReleaseProperties properties;

    ReleaseController(ReleaseProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/latest")
    ResponseEntity<LatestReleaseResponse> latest() {
        String version = properties.version().strip();

        if (version.isEmpty()) {
            return ResponseEntity.ok(new LatestReleaseResponse(null, null, null, null));
        }

        String releases = "https://github.com/" + properties.repository() + "/releases";
        String minimumVersion = properties.minimumVersion().strip();

        return ResponseEntity.ok(new LatestReleaseResponse(
                version,
                releases + "/download/v" + version + "/novel-realm-" + version + ".apk",
                releases + "/tag/v" + version,
                minimumVersion.isEmpty() ? null : minimumVersion));
    }
}
