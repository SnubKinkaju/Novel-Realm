package com.novelrealm.mobile.feature.messages.start

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.CommonNovelsResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapSpec
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapStack
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.messages.preview.avatar
import java.time.ZoneId

private const val CONTEXT_LINES = 2
private val CoverSize = DpSize(28.dp, 40.dp)
private val CoverOverlap = 10.dp
private val CoverCorner = RoundedCornerShape(NrSpace.xs)
private val CardGap = NrSpace.md + NrSpace.hair

/** Who the conversation is with, at the very start of its history: the face, the context, the novels in common. */
internal data class StartCardSpec(val peer: DirectMemberResponse, val profile: MemberProfileResponse?,
    val common: CommonNovelsResponse?)

/** A compact card, as Instagram opens a conversation: the whole card leads to the profile. */
@Composable
internal fun ConversationStartCard(spec: StartCardSpec, onProfile: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // The light raised surface is as white as the page under it: the light theme raises on the subtle grey.
    val fill = if (materialAppearance().dark) colors.surfaceContainerHigh else colors.surfaceVariant
    val common = spec.common?.takeIf { it.count > 0 && it.novels.isNotEmpty() }

    Column(modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.lg, top = NrSpace.sm,
        bottom = NrSpace.xl)) {
        Column(Modifier.fillMaxWidth().clip(NrShape.large).background(fill)
            .clickable(onClickLabel = "Ouvrir le profil de ${spec.peer.pseudo}", role = Role.Button,
                onClick = onProfile).semantics(mergeDescendants = true) {}.padding(NrLayout.cardInset),
            verticalArrangement = Arrangement.spacedBy(CardGap)) {
            PeerLine(spec)

            if (common != null) {
                NrDivider()
                CommonLine(common, fill)
            }
        }
    }
}

@Composable
private fun PeerLine(spec: StartCardSpec) {
    val colors = MaterialTheme.colorScheme
    val context = spec.profile?.let { startContext(it, ZoneId.systemDefault()) }.orEmpty()

    Row(horizontalArrangement = Arrangement.spacedBy(CardGap), verticalAlignment = Alignment.CenterVertically) {
        UserAvatar(spec.peer.avatar(), NrAvatarSize.feature)

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            Text(spec.peer.pseudo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (context.isNotEmpty()) {
                Text(context, color = colors.onSurfaceVariant, maxLines = CONTEXT_LINES,
                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            }
        }

        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(NrSize.iconInline),
            colors.onSurfaceVariant)
    }
}

/** « 3 romans en commun » over the titles, beside their overlapping covers. */
@Composable
private fun CommonLine(common: CommonNovelsResponse, ring: Color) {
    val novels = common.novels

    Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
        NrOverlapStack(NrOverlapSpec(novels.size, CoverSize, CoverOverlap, CoverCorner, NrSpace.hair, ring)) { index ->
            NovelCover(novels[index].coverUrl, null, Modifier.fillMaxSize(),
                CoverFrame(shape = CoverCorner, fallbackTitle = novels[index].title))
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NrSpace.hair)) {
            Text(commonCount(common.count), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(commonTitles(common), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        }
    }
}
