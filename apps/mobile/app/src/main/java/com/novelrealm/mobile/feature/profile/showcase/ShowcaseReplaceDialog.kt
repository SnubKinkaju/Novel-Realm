package com.novelrealm.mobile.feature.profile.showcase

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceRole
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

private val COVER_WIDTH = 36.dp

/** The full shelf and the novel the owner tried to add: which chosen one gives it its place. */
internal data class ShowcaseReplacement(val incoming: ShowcaseNovelResponse, val chosen: List<ShowcaseNovelResponse>)

/** Says why a fourth novel does not go in, and lets the owner trade it for one of the three in a single tap. */
@Composable
internal fun ShowcaseReplaceDialog(replacement: ShowcaseReplacement, onReplace: (Long) -> Unit, onCancel: () -> Unit) {
    val title = pluralStringResource(R.plurals.profile_showcase_limit_title, MAX_SHOWCASE, MAX_SHOWCASE)
    val prompt = stringResource(R.string.profile_showcase_replace_prompt, replacement.incoming.title)

    Dialog(onDismissRequest = onCancel) {
        NrSurface(NrSurfaceSpec(NrSurfaceRole.Raised, NrShape.hero, NrElevation.modal),
            Modifier.semantics { paneTitle = title }) {
            Column(Modifier.padding(vertical = NrSpace.xl), verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
                NrText(NrTextRole.Title, title, Modifier.padding(horizontal = NrSpace.xl))
                NrText(NrTextRole.Body, prompt,
                    Modifier.padding(horizontal = NrSpace.xl))
                replacement.chosen.forEach { novel -> ReplaceRow(novel) { onReplace(novel.id) } }
                NrButton(NrButtonSpec(stringResource(R.string.common_cancel), NrButtonKind.Text), onCancel,
                    Modifier.align(Alignment.End).padding(end = NrSpace.md))
            }
        }
    }
}

@Composable
private fun ReplaceRow(novel: ShowcaseNovelResponse, replace: () -> Unit) {
    val replaceLabel = stringResource(R.string.profile_showcase_replace_description, novel.title)
    Row(Modifier.fillMaxWidth().heightIn(min = NrSize.row).clickable(role = Role.Button,
        onClickLabel = replaceLabel, onClick = replace)
        .padding(horizontal = NrSpace.xl, vertical = NrSpace.xs), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        NovelCover(novel.coverImageUrl, null, Modifier.width(COVER_WIDTH).clip(NrShape.tiny),
            CoverFrame(shape = NrShape.tiny, fallbackTitle = novel.title, artworkKey = novel.title))
        Text(novel.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}
