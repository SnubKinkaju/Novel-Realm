package com.novelrealm.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.navigation.AppRoot
import com.novelrealm.mobile.ui.theme.NovelRealmTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NovelRealmContent() }
    }
}

// The surface paints the background of every screen with the colour of the theme: the full-screen destinations have
// no Scaffold, and without it they showed the white window of Android, unreadable under the light text of the dark
// theme. It handles no inset, so no Scaffold nests in another.
@Composable
private fun NovelRealmContent() {
    val preferences by ServiceLocator.preferencesStore.state.collectAsState()

    NovelRealmTheme(themeMode = preferences.themeMode, accent = preferences.accent) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            AppRoot()
        }
    }
}
