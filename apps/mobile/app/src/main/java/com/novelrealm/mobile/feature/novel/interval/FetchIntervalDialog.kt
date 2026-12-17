// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, SetIntervalDialog of app/src/main/java/eu/kanade/presentation/manga/
// components/MangaDialogs.kt.
// Modified for Novel Realm: the custom interval is offered in every build.
package com.novelrealm.mobile.feature.novel.interval

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.schedule.FetchInterval
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.picker.WheelSpec
import com.novelrealm.mobile.core.designsystem.picker.WheelTextPicker
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import kotlin.math.absoluteValue
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Mihon's dialog of the smart update: when new chapters are expected, and a custom interval, 0 being the default. A
 * novel's [interval] is in days, negative when the member set it.
 */
@Composable
internal fun FetchIntervalDialog(interval: Int, nextUpdate: Instant?, onDismissRequest: () -> Unit,
    onConfirm: (Int) -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(if (interval < 0) -interval else 0) }
    val days = remember(nextUpdate) {
        nextUpdate?.let { ((it - Clock.System.now()).inWholeDays).coerceAtLeast(0).toInt() }
    }

    NrConfirmDialog(NrConfirmation(stringResource(R.string.novel_interval_title), expectedUpdate(days, interval),
        stringResource(R.string.novel_chapter_settings_ok_label)), NrConfirmEvents({
            onConfirm(selected)
            onDismissRequest()
        }, onDismissRequest)) {
        NrText(NrTextRole.Body, stringResource(R.string.novel_interval_custom_label))
        IntervalWheel(selected) { selected = it }
    }
}

@Composable
@ReadOnlyComposable
private fun expectedUpdate(days: Int?, interval: Int): String =
    if (days != null && interval >= 0) {
        stringResource(R.string.novel_interval_expected_message,
            pluralStringResource(R.plurals.novel_interval_days_count, days, days),
            pluralStringResource(R.plurals.novel_interval_days_count, interval.absoluteValue, interval.absoluteValue))
    } else {
        stringResource(R.string.novel_interval_expected_none_message)
    }

/** Mihon's wheel of the custom interval: « Default », then each number of days up to the longest. */
@Composable
private fun IntervalWheel(days: Int, onChange: (Int) -> Unit) {
    val default = stringResource(R.string.novel_interval_default_label)
    val items = remember(default) { (0..FetchInterval.MAX_INTERVAL).map { if (it == 0) default else it.toString() } }

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val wheel = WheelSpec(items, days)

        WheelTextPicker(wheel.copy(size = DpSize(maxWidth / 2, wheel.size.height)), onChange)
    }
}
