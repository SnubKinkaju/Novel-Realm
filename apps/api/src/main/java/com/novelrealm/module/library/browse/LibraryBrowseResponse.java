package com.novelrealm.module.library.browse;

import java.util.Map;

import com.novelrealm.module.library.entry.ReadingStatus;
import com.novelrealm.module.library.filing.LibraryItemResponse;
import com.novelrealm.platform.web.PageResponse;

public record LibraryBrowseResponse(PageResponse<LibraryItemResponse> items, long scopeTotal, Map<ReadingStatus, Long> statusCounts) {}
