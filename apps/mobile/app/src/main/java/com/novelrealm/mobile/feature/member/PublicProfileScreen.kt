package com.novelrealm.mobile.ui.social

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.date.dateLabel
import com.novelrealm.mobile.ui.placeholder.EmptyScreen
import com.novelrealm.mobile.ui.placeholder.LoadingScreen
import com.novelrealm.mobile.ui.profilecard.ProfileBio
import com.novelrealm.mobile.ui.profilecard.ProfileChip
import com.novelrealm.mobile.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.ui.profilecard.ProfileHero

private const val VIEW_MODEL_KEY_PREFIX = "public-profile-"
private const val BACK_BUTTON_ALPHA = 0.35f

@Composable
fun PublicProfileScreen(
    userId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PublicProfileViewModel = viewModel(key = VIEW_MODEL_KEY_PREFIX + userId) {
        PublicProfileViewModel(userId, ServiceLocator.userRepository)
    },
) {
    val state by viewModel.state.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val user = state.user

        when {
            state.isLoading -> LoadingScreen()

            user == null -> EmptyScreen(
                message = state.error ?: "Profil indisponible.",
                actionLabel = "Réessayer",
                onAction = viewModel::load,
            )

            else -> PublicProfileContent(user)
        }

        BackButton(onBack)
    }
}

@Composable
private fun PublicProfileContent(user: PublicUserDto) {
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

            if (!user.bio.isNullOrBlank()) {
                ProfileBio(bio = user.bio, modifier = Modifier.padding(top = 12.dp))
            }

            if (!user.createdAt.isNullOrBlank()) {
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
