package com.novelrealm.module.library.category;

import java.util.List;

import com.novelrealm.module.catalog.novel.NovelResponse;

public record CategoryDetailResponse(
        Long id,
        String name,
        List<NovelResponse> novels
) {}
