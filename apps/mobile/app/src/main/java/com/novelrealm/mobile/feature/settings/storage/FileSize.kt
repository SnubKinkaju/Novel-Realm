package com.novelrealm.mobile.feature.settings.storage

import android.content.Context
import android.text.format.Formatter

internal fun Context.fileSize(bytes: Long): String = Formatter.formatShortFileSize(this, bytes.coerceAtLeast(0))
