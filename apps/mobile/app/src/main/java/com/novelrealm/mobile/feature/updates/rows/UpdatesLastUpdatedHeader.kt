package com.novelrealm.mobile.feature.updates.rows

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.libraryupdate.run.ManualUpdate
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal fun LazyListScope.updatesLastUpdatedItem(lastUpdated: Long, report: ManualUpdate?) {
    item(key = "updates-lastUpdated", contentType = "lastUpdated") {
        UpdatesLastUpdatedHeader(lastUpdated, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null), report)
    }
}

/** The date is the last successful check. The optional report describes the latest manual attempt in this session. */
@Composable
internal fun UpdatesLastUpdatedHeader(lastUpdated: Long, modifier: Modifier = Modifier, report: ManualUpdate? = null) {
    var expanded by remember(report) { mutableStateOf(false) }
    val summary = report?.summary
    val arrow = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore
    val label = stringResource(if (expanded) R.string.library_report_hide else R.string.library_report_show)
    val toggle = if (summary == null) Modifier else Modifier.heightIn(min = NrSize.touch)
        .clickable(role = Role.Button, onClickLabel = label) { expanded = !expanded }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().then(toggle).padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
            verticalAlignment = Alignment.CenterVertically) {
            NrText(NrTextRole.Inherit, lastCheck(lastUpdated), Modifier.weight(1f),
                NrTextOptions(fontStyle = FontStyle.Italic))

            if (summary != null) {
                NrIcon(NrIconSpec(arrow, null), Modifier.size(NrSize.iconInline))
            }
        }

        if (expanded && report != null) ManualReport(report)
    }
}

@Composable
private fun ManualReport(report: ManualUpdate) {
    val summary = report.summary ?: return
    val scope = if (report.categoryId == null) R.string.library_report_global else R.string.library_report_category

    Column(Modifier.padding(start = NrSpace.lg, end = NrSpace.lg, bottom = NrSpace.sm)) {
        NrText(NrTextRole.Label, stringResource(scope))
        NrText(NrTextRole.Secondary, stringResource(R.string.library_update_summary, summary.checked,
            summary.failed, report.skipped, summary.newChapters))
    }
}

@Composable
@ReadOnlyComposable
private fun lastCheck(lastUpdated: Long): String {
    val now = System.currentTimeMillis()
    val since = when {
        lastUpdated <= 0L -> stringResource(R.string.updates_last_updated_never)
        now - lastUpdated < DateUtils.MINUTE_IN_MILLIS -> stringResource(R.string.ui_date_just_now_label)
        else -> DateUtils.getRelativeTimeSpanString(lastUpdated, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }

    return stringResource(R.string.updates_last_updated_message, since)
}
