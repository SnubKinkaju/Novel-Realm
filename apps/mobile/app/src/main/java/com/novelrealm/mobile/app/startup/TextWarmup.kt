package com.novelrealm.mobile.app.startup

import android.text.StaticLayout
import android.text.TextPaint

private const val SAMPLE = "Bibliothèque Récents Explorer Fil Profil"

private const val SAMPLE_SIZE = 42f

private const val SAMPLE_WIDTH = 1080

/**
 * The first line of text a process lays out costs 9 ms, where the fonts and the line breaker load; the next ones cost a
 * tenth of a millisecond. Laid out here, on a worker while the activity starts, the first frame no longer pays it.
 */
internal fun warmTextStack() {
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = SAMPLE_SIZE }

    StaticLayout.Builder.obtain(SAMPLE, 0, SAMPLE.length, paint, SAMPLE_WIDTH).build()
}
