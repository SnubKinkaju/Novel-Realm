package com.novelrealm.mobile.core.data.source.novelfrance

import kotlinx.serialization.json.Json

internal const val NOVEL_PATH = "/novel/"

internal val novelFranceJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
