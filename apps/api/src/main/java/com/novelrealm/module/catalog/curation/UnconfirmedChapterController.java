package com.novelrealm.module.catalog.curation;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.novelrealm.module.account.admin.AdminAccessService;

/**
 * The removal of the chapters of an edition that one member's report alone vouches for, for the administrators of
 * {@code app.admin-emails}, through the API alone. See docs/runbooks/remove-unconfirmed-chapters.md.
 */
@RestController
@RequestMapping("/api/admin/editions")
class UnconfirmedChapterController {

    private final AdminAccessService adminAccess;
    private final UnconfirmedChapterService unconfirmedChapters;

    UnconfirmedChapterController(AdminAccessService adminAccess, UnconfirmedChapterService unconfirmedChapters) {
        this.adminAccess = adminAccess;
        this.unconfirmedChapters = unconfirmedChapters;
    }

    @DeleteMapping("/{editionId}/unconfirmed-chapters")
    UnconfirmedChapterPurgeResponse remove(@PathVariable Long editionId, Authentication authentication) {
        adminAccess.require(authentication);

        return unconfirmedChapters.remove(editionId);
    }
}
