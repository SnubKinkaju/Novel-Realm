package com.novelrealm.mobile.feature.socialfeed.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.ReportReason
import com.novelrealm.mobile.core.designsystem.sheet.NrSheet
import com.novelrealm.mobile.core.designsystem.sheet.NrSheetSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

/** The reasons of a report, one tap each; the post or the reply leaves the reader's page at once. */
@Composable
internal fun ReportSheet(onDismiss: () -> Unit, title: String = "Signaler la publication",
    report: (ReportReason) -> Unit) {
    NrSheet(NrSheetSpec(title), onDismiss) {
        REASONS.forEach { (reason, label) ->
            NrText(NrTextRole.Body, label, Modifier.fillMaxWidth().heightIn(min = NrSize.row)
                .clickable { report(reason) }.padding(horizontal = NrSpace.lg).wrapContentHeight())
        }
    }
}

private val REASONS = listOf(
    ReportReason.SPOILER to "Spoiler mal placé",
    ReportReason.HARASSMENT to "Harcèlement",
    ReportReason.INAPPROPRIATE to "Contenu inapproprié",
    ReportReason.SPAM to "Spam",
    ReportReason.OTHER to "Autre",
)
