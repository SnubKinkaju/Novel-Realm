package com.novelrealm.mobile.feature.auth.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.feature.auth.login.LoginNavigation
import com.novelrealm.mobile.feature.auth.login.LoginScreen
import com.novelrealm.mobile.feature.auth.register.RegisterNavigation
import com.novelrealm.mobile.feature.auth.register.RegisterScreen

@Composable
fun AuthScreen(modifier: Modifier = Modifier) {
    var registering by rememberSaveable { mutableStateOf(false) }

    AuthStage(registering, modifier) { shown ->
        if (shown) {
            RegisterScreen(navigation = RegisterNavigation(onOpenLogin = { registering = false }))
        } else {
            LoginScreen(navigation = LoginNavigation(onOpenRegister = { registering = true }))
        }
    }
}
