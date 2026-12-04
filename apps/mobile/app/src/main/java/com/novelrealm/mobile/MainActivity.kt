package com.novelrealm.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.app.notify.display.pushTargetOf
import com.novelrealm.mobile.app.root.AppRootAction
import com.novelrealm.mobile.app.root.AppRootScreen
import com.novelrealm.mobile.app.root.AppRootViewModel

class MainActivity : ComponentActivity() {

    // The same instance as the root screen's: both ask the ViewModel store of the activity, under the default key.
    private val rootViewModel: AppRootViewModel by viewModels { AppRootViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // A recreated activity carries the intent it was started with, whose notification was opened already.
        if (savedInstanceState == null) openNotification(intent)

        setContent { AppRootScreen() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openNotification(intent)
    }

    // Back from the settings of Android, or from the request of the permission: the server learns what changed.
    override fun onResume() {
        super.onResume()
        (application as? PushComponentsOwner)?.pushComponents?.onAppVisible()
    }

    private fun openNotification(intent: Intent) {
        pushTargetOf(intent)?.let { target -> rootViewModel.onAction(AppRootAction.OpenNotification(target)) }
    }
}
