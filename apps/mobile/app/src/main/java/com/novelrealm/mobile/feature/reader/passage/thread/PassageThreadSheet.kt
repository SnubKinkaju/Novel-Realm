package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.theme.NovelCommentSheetDark
import com.novelrealm.mobile.feature.reader.passage.composer.PassageComposerSection
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialUiState

private const val PASSAGE_TITLE = "Ce passage"
private const val EMPTY_DISCUSSION_TITLE = "Discussion"
private const val ONE_COMMENT_TITLE = "1 commentaire"
private const val COMMENTS_SUFFIX = "commentaires"

/** The sheet keeps a fixed share of the height left above the keyboard, whatever its content. */
private const val SHEET_HEIGHT_FRACTION = 0.7f

/** Below this luminance the surface is dark, whatever reader theme it comes from. */
private const val DARK_SURFACE_LUMINANCE = 0.5f
private const val DIVIDER_ALPHA = 0.08f

private val SheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

/**
 * The sheet of a passage: its discussion and the input, at once, with no intermediate menu, since the reader touches
 * a mark to read what was said. The passage itself is not repeated: it is right behind the sheet, where it was touched.
 */
@Composable
fun PassageThreadSheet(
    uiState: PassageSocialUiState,
    showComments: Boolean,
    onAction: (PassageSocialAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = rememberSheetDismissState()
    val connection = remember(sheet, onAction) {
        SheetDismissConnection(sheet, onDismiss = { onAction(PassageSocialAction.CloseThread) })
    }

    // Keyed on the open block rather than run once: the enter-exit animation may reuse the sheet when it reopens right
    // after closing, with a stale offset that would keep it off screen. Only an opening docks it: docking on closing
    // would jump the sheet back under the finger before it slides out.
    LaunchedEffect(uiState.threadBlock) {
        if (uiState.threadBlock != null) sheet.dock()
    }

    Surface(
        color = threadSheetColor(),
        shape = SheetShape,
        // A tonal elevation would tint the chosen colour lighter: the relief comes from the shadow only.
        tonalElevation = 0.dp,
        shadowElevation = 20.dp,
        modifier = modifier
            // First in the chain, so that the sheet rises above the keyboard instead of hiding its input under it.
            .imePadding()
            .fillMaxWidth()
            .fillMaxHeight(SHEET_HEIGHT_FRACTION)
            .dismissibleSheet(sheet, connection)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
    ) {
        ThreadSheetContent(uiState = uiState, showComments = showComments, onAction = onAction, sheet = sheet)
    }
}

@Composable
private fun ThreadSheetContent(
    uiState: PassageSocialUiState,
    showComments: Boolean,
    onAction: (PassageSocialAction) -> Unit,
    sheet: SheetDismissState,
) {
    // The sheet carries the keyboard inset: the content only keeps clear of the navigation bar.
    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
        ThreadSheetHeader(
            title = if (showComments) commentCountTitle(uiState.thread.size) else PASSAGE_TITLE,
            onAction = onAction,
            sheet = sheet,
        )

        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = DIVIDER_ALPHA)),
        )

        if (showComments) {
            ThreadCommentList(
                loading = uiState.threadLoading,
                thread = uiState.thread,
                onAction = onAction,
                modifier = Modifier.weight(1f),
            )
        }

        uiState.error?.let { message -> ThreadErrorBanner(message = message) }

        if (showComments) {
            Spacer(Modifier.height(4.dp))
            PassageComposerSection(uiState = uiState, onAction = onAction)
        }
    }
}

/** A deep neutral grey on a dark surface, rather than the warmer default surface; the surface itself on a light one. */
@Composable
@ReadOnlyComposable
private fun threadSheetColor(): Color {
    val surface = MaterialTheme.colorScheme.surface

    return if (surface.luminance() < DARK_SURFACE_LUMINANCE) NovelCommentSheetDark else surface
}

private fun commentCountTitle(count: Int): String = when (count) {
    0 -> EMPTY_DISCUSSION_TITLE
    1 -> ONE_COMMENT_TITLE
    else -> "$count $COMMENTS_SUFFIX"
}
