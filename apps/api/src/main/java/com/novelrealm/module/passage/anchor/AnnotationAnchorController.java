package com.novelrealm.module.passage.anchor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The stored anchor of any annotation the reader may see, so that a notification, a push or a shared passage lands on
 * its paragraph without copying the hashes. {@code reveal} opens an annotation the spoiler gate keeps closed.
 */
@RestController
@RequestMapping("/api")
class AnnotationAnchorController {

    private final AnnotationAnchorService anchorService;

    AnnotationAnchorController(AnnotationAnchorService anchorService) {
        this.anchorService = anchorService;
    }

    @GetMapping("/passages/annotations/{annotationId}/anchor")
    ResponseEntity<AnnotationAnchorResponse> anchor(
            @PathVariable Long annotationId,
            @RequestParam(defaultValue = "false") boolean reveal,
            Authentication authentication) {
        return ResponseEntity.ok(anchorService.anchor(authentication.getName(), annotationId, reveal));
    }
}
