package com.novelrealm.mobile.feature.review.overview

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.field.NrTextField
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.review.rating.RatingBar

internal const val REVIEW_LENGTH = 2_000

@Composable
internal fun MyReviewCard(page: ReviewsUiState, onAction: (ReviewsAction) -> Unit, modifier: Modifier = Modifier) {
    val form = page.myReviewForm
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(form.body)) }


    val lengthError = pluralStringResource(R.plurals.review_editor_length_error, REVIEW_LENGTH, REVIEW_LENGTH)
        .takeIf { value.text.trim().length > REVIEW_LENGTH }
    val submit = when {
        page.isSaving -> NrButtonStatus.Loading
        form.canSave -> NrButtonStatus.Ready
        else -> NrButtonStatus.Disabled
    }

    Column(modifier.padding(NrSpace.lg), verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        Column {
            NrText(NrTextRole.Section, stringResource(R.string.review_editor_rating_title))
            RatingBar(form.rating, onRate = { if (!page.isSaving) onAction(ReviewsAction.Rate(it)) })
        }

        NrTextField(NrFieldModel(value, stringResource(R.string.review_editor_comment_hint), NrFieldKind.Multiline,
            error = lengthError,
            enabled = !page.isSaving, clearable = false), NrFieldEvents({
            value = it
            onAction(ReviewsAction.ChangeBody(it.text))
        }))

        page.formError?.let {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.error) {
                NrText(NrTextRole.Secondary, it.resolve(), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }

        NrButton(NrButtonSpec(stringResource(if (form.published) R.string.review_editor_save_label
            else R.string.review_editor_publish_label),
            state = submit),
            { onAction(ReviewsAction.Save) }, Modifier.fillMaxWidth())
        if (form.published) NrButton(NrButtonSpec(stringResource(R.string.review_editor_delete_label),
            NrButtonKind.Text),
            { onAction(ReviewsAction.Delete) }, Modifier.fillMaxWidth())
    }
}
