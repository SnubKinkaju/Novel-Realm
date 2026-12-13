package com.novelrealm.mobile.feature.review.rating

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.materialColors
import com.novelrealm.mobile.R

private const val MAX_RATING = 5

val RatingRange = 1..MAX_RATING

@Composable
internal fun RatingBar(rating: Int, modifier: Modifier = Modifier, size: Dp = NrSize.iconMeta,
    onRate: ((Int) -> Unit)? = null) {
    val ratingDescription = stringResource(R.string.review_rating_description, rating, MAX_RATING)
    val semantics = if (onRate == null) Modifier.clearAndSetSemantics { contentDescription = ratingDescription }
        else Modifier.selectableGroup()

    Row(modifier.then(semantics)) {
        RatingRange.forEach { star -> RatingStar(star, rating, size, onRate) }
    }
}

@Composable
private fun RatingStar(star: Int, rating: Int, size: Dp, onRate: ((Int) -> Unit)?) {
    val colors = materialColors()
    val scheme = MaterialTheme.colorScheme
    val filled = star <= rating
    val icon = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder
    val color = if (filled) scheme.primary else colors.inkMuted
    val label = pluralStringResource(R.plurals.review_rating_star_label, star, star)

    CompositionLocalProvider(LocalContentColor provides color) {
        if (onRate == null) NrIcon(NrIconSpec(icon, size = size))
        else NrIconButton(NrIconButtonSpec(label, icon, checked = rating == star), { onRate(star) })
    }
}
