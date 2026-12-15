package com.novelrealm.module.catalog.sheet;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;

/**
 * The report of a sheet, in one transaction: the member may report, the source and the addresses are those of an
 * extension, then the work, its edition and the new chapters are stored. A report of the same page waits for the one
 * under way, so that two members reporting it together create one work.
 */
@Service
class SheetService {

    private final UserDirectoryService directory;
    private final AttemptThrottleService throttle;
    private final SheetValidator validator;
    private final SheetEditionService sheetEditions;
    private final SheetChapterService sheetChapters;

    SheetService(UserDirectoryService directory, AttemptThrottleService throttle, SheetValidator validator,
            SheetEditionService sheetEditions, SheetChapterService sheetChapters) {
        this.directory = directory;
        this.throttle = throttle;
        this.validator = validator;
        this.sheetEditions = sheetEditions;
        this.sheetChapters = sheetChapters;
    }

    /**
     * Stores what a member read of a novel on a source: the first report of a page creates its work and its edition,
     * a later one adds the chapters the edition does not hold yet.
     *
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the member reported too many
     *     sheets within the hour
     */
    @Transactional
    SheetReportResponse report(String email, SheetReportRequest request) {
        Long reporterId = directory.requireIdByEmail(email);
        throttle.requireSheetReportAllowed(reporterId);

        SheetReportRequest report = validator.validated(request);
        SheetEditionService.ReportedEdition edition = sheetEditions.editionOf(report, reporterId);

        return sheetChapters.add(edition, report.chapters(), reporterId);
    }

    /** The novels known among these pages of sources; an unknown one is left out. */
    List<SheetLookupResponse> lookup(SheetLookupRequest request) {
        return sheetEditions.lookup(request);
    }
}
