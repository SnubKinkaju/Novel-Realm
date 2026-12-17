package com.novelrealm.mobile.feature.messages.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.CommonNovelsResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MemberProfileResponse
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapSpec
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapStack
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.surface.NrSurface
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceSpec
import com.novelrealm.mobile.core.designsystem.surface.NrSurfaceTint
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.messages.preview.avatar
import java.time.ZoneId
import java.util.Locale

private const val CONTEXT_LINES = 2
private val CoverSize = NrSocialGeometry.sharedCover
private val CoverOverlap = NrSocialGeometry.coverOverlap
private val CoverCorner = NrShape.tiny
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
    val profileDescription = stringResource(com.novelrealm.mobile.R.string.messages_start_open_profile,
        spec.peer.pseudo)

    Column(modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.lg, top = NrSpace.sm,
        bottom = NrSpace.xl)) {
        val card = NrSurfaceSpec(tint = NrSurfaceTint(fill, colors.onSurface), clickLabel = profileDescription)

        NrSurface(card, Modifier.fillMaxWidth(), onProfile) {
            Column(Modifier.padding(NrLayout.cardInset), verticalArrangement = Arrangement.spacedBy(CardGap)) {
                PeerLine(spec)

                if (common != null) {
                    NrDivider()
                    CommonLine(common, fill)
                }
            }
        }
    }
}

@Composable
private fun PeerLine(spec: StartCardSpec) {
    val colors = MaterialTheme.colorScheme
    val locale = Locale.forLanguageTag(LocalConfiguration.current.locales[0].toLanguageTag())
    val context = spec.profile?.let { startContext(it, ZoneId.systemDefault(), locale) }.orEmpty()
    val contextOne = context.getOrNull(0)?.resolve()
    val contextTwo = context.getOrNull(1)?.resolve()
    val contextThree = context.getOrNull(2)?.resolve()
    val contextText = listOfNotNull(contextOne, contextTwo, contextThree).joinToString(" · ")

    Row(horizontalArrangement = Arrangement.spacedBy(CardGap), verticalAlignment = Alignment.CenterVertically) {
        UserAvatar(spec.peer.avatar(), NrAvatarSize.feature)

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            NrText(NrTextRole.Section, spec.peer.pseudo,
                options = NrTextOptions(fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis))

            if (context.isNotEmpty()) {
                NrText(NrTextRole.Meta, contextText,
                    options = NrTextOptions(color = colors.onSurfaceVariant, maxLines = CONTEXT_LINES,
                        overflow = TextOverflow.Ellipsis))
            }
        }

        NrIcon(NrIconSpec(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null), Modifier.size(NrSize.iconInline),
            tint = colors.onSurfaceVariant)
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
            NrText(NrTextRole.Label, commonCount(common.count).resolve(), options = NrTextOptions(maxLines = 1))
            NrText(NrTextRole.Meta, commonTitles(common).resolve(),
                options = NrTextOptions(color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis))
        }
    }
}
