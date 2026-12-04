package com.novelrealm.mobile.feature.reader.quote.creation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val CONFIRMATION_MILLIS = 2200L

/** A brief pill above the bottom of the reader: a quote is a discreet gesture, worth neither a dialog nor a screen. */
@Composable
fun BoxScope.QuoteConfirmationBanner(
    message: String?,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnExpire by rememberUpdatedState(onExpire)

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut(),
        modifier = modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 96.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            shape = CircleShape,
            tonalElevation = 6.dp,
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(CONFIRMATION_MILLIS)
            currentOnExpire()
        }
    }
}
