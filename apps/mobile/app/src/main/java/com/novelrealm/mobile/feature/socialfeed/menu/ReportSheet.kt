package com.novelrealm.mobile.feature.socialfeed.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import com.novelrealm.client.model.ReportReason
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

/** The reasons of a report, one tap each; the post or the reply leaves the reader's page at once. */
@Composable
internal fun ReportSheet(
    onDismiss: () -> Unit,
    @StringRes title: Int = com.novelrealm.mobile.R.string.feed_report_post_title,
    report: (ReportReason) -> Unit) {
    val labels = listOf(stringResource(com.novelrealm.mobile.R.string.feed_report_spoiler_reason),
        stringResource(com.novelrealm.mobile.R.string.feed_report_harassment_reason),
        stringResource(com.novelrealm.mobile.R.string.feed_report_inappropriate_reason),
        stringResource(com.novelrealm.mobile.R.string.feed_report_spam_reason),
        stringResource(com.novelrealm.mobile.R.string.feed_report_other_reason))
    NrSheet(NrSheetSpec(stringResource(title)), onDismiss) {
        REASONS.forEachIndexed { index, reason ->
            NrText(NrTextRole.Body, labels[index], Modifier.fillMaxWidth().heightIn(min = NrSize.row)
                .clickable { report(reason) }.padding(horizontal = NrSpace.lg).wrapContentHeight())
        }
    }
}

private val REASONS = listOf(ReportReason.SPOILER, ReportReason.HARASSMENT, ReportReason.INAPPROPRIATE,
    ReportReason.SPAM, ReportReason.OTHER)
