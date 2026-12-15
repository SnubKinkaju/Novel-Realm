package com.novelrealm.module.catalog.curation;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.catalog.merge.WorkMergeResponse;

/**
 * The merge of two works, for the administrators of {@code app.admin-emails}, through the API alone. See
 * docs/runbooks/merge-two-works.md.
 */
@RestController
@RequestMapping("/api/admin/works")
class WorkMergeController {

    private final AdminAccessService adminAccess;
    private final WorkMergeService mergeService;

    WorkMergeController(AdminAccessService adminAccess, WorkMergeService mergeService) {
        this.adminAccess = adminAccess;
        this.mergeService = mergeService;
    }

    /** Merges the absorbed work into the kept one; asked again once done, it answers the same merge. */
    @PostMapping("/merge")
    WorkMergeResponse merge(@Valid @RequestBody WorkMergeRequest request, Authentication authentication) {
        adminAccess.require(authentication);

        return mergeService.merge(authentication.getName(), request);
    }
}
