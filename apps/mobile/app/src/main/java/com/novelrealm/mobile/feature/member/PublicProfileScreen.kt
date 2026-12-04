package com.novelrealm.mobile.feature.member

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.ui.date.dateLabel
import com.novelrealm.mobile.core.ui.profilecard.ProfileBio
import com.novelrealm.mobile.core.ui.profilecard.ProfileChip
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.core.ui.profilecard.ProfileHero

private const val VIEW_MODEL_KEY_PREFIX = "public-profile-"
private const val BACK_BUTTON_ALPHA = 0.35f

@Composable
fun PublicProfileScreen(
    route: PublicProfileRoute,
    navigation: PublicProfileNavigation,
    modifier: Modifier = Modifier,
    viewModel: PublicProfileViewModel = viewModel(
        key = VIEW_MODEL_KEY_PREFIX + route.userId,
        factory = PublicProfileViewModel.factory(route.userId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PublicProfileContent(
        uiState = uiState,
        onAction = { action ->
            if (action == PublicProfileAction.Back) navigation.onBack() else viewModel.onAction(action)
        },
        modifier = modifier,
    )
}

@Composable
internal fun PublicProfileContent(
    uiState: PublicProfileUiState,
    onAction: (PublicProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val user = uiState.user

        when {
            uiState.isLoading -> LoadingScreen()

            user == null -> EmptyScreen(
                message = uiState.error ?: "Profil indisponible.",
                actionLabel = "Réessayer",
                onAction = { onAction(PublicProfileAction.Retry) },
            )

            else -> PublicProfileDetails(user)
        }

        BackButton(onBack = { onAction(PublicProfileAction.Back) })
    }
}

@Composable
private fun PublicProfileDetails(user: UserResponse) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        ProfileHero(header = ProfileHeader(user.pseudo, user.bannerUrl, user.avatarUrl)) {
            Text(
                text = user.pseudo,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )

            val bio = user.bio

            if (!bio.isNullOrBlank()) {
                ProfileBio(bio = bio, modifier = Modifier.padding(top = 12.dp))
            }

            if (user.createdAt.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                ProfileChip(text = "Lecteur depuis le ${dateLabel(user.createdAt)}")
            }
        }
    }
}

/** Laid over the banner: a real top app bar would cut it. */
@Composable
private fun BackButton(onBack: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .statusBarsPadding()
            .padding(8.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = BACK_BUTTON_ALPHA))
            .clickable(onClick = onBack),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Retour",
            tint = Color.White,
        )
    }
}
