package com.novelrealm.module.social.suggestion;

import org.jspecify.annotations.Nullable;

public record NovelFaceResponse(long id, String title, @Nullable String coverUrl) {}
