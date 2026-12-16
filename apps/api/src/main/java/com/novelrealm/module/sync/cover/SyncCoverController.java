package com.novelrealm.module.sync.cover;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.novelrealm.module.sync.cover.SyncCoverService.StoredCover;

/** The images of the member's custom covers, by the SHA-256 of their bytes; a member reads only their own. */
@RestController
@RequestMapping("/api/sync/covers")
class SyncCoverController {

    private final SyncCoverService covers;

    SyncCoverController(SyncCoverService covers) {
        this.covers = covers;
    }

    /** Idempotent: the same image under the same hash answers the same. */
    @PutMapping(path = "/{sha256}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void upload(@PathVariable String sha256, @RequestParam("image") MultipartFile image, Authentication auth) {
        covers.upload(auth.getName(), sha256, image);
    }

    @GetMapping(path = "/{sha256}",
            produces = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE, SyncCoverService.WEBP})
    ResponseEntity<Resource> download(@PathVariable String sha256, Authentication auth) {
        StoredCover cover = covers.download(auth.getName(), sha256);

        return ResponseEntity.ok().contentType(cover.type()).body(new FileSystemResource(cover.file()));
    }
}
