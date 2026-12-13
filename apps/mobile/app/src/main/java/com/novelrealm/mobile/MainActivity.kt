package com.novelrealm.mobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.novelrealm.mobile.app.cardprinter.CardPrinting
import com.novelrealm.mobile.app.cardprinter.CardPrintingOwner
import com.novelrealm.mobile.app.notify.display.pushTargetOf
import com.novelrealm.mobile.app.root.AppRootAction
import com.novelrealm.mobile.app.root.AppRootScreen
import com.novelrealm.mobile.app.root.AppRootViewModel
import com.novelrealm.mobile.core.data.language.AppLocale
import com.novelrealm.mobile.core.ui.startup.FirstDrawGate
import com.novelrealm.mobile.core.ui.startup.FirstDrawOwner

class MainActivity : ComponentActivity(), FirstDrawOwner, CardPrintingOwner {

    // The same instance as the root screen's: both ask the ViewModel store of the activity, under the default key.
    private val rootViewModel: AppRootViewModel by viewModels { AppRootViewModel.Factory }

    private val app: NovelRealmApp?
        get() = application as? NovelRealmApp

    private var gate = FirstDrawGate(held = false)
    override val firstDrawGate: FirstDrawGate get() = gate

    private var printing: CardPrinting? = null

    // Below Android 13, and while no language is chosen, the system does not apply the app's language: the activity
    // takes it here, before its resources exist.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // A recreated activity carries the intent it was started with, whose notification was opened already.
        if (savedInstanceState == null) openNotification(intent)

        gate = FirstDrawGate(held = savedInstanceState == null && opensLibrary(intent))
        setContent { AppRootScreen() }
        gate.hold(findViewById(android.R.id.content)) { window.decorView.post { app?.onFirstFrame() } }
    }

    /** A plain launch of a signed-in reader opens on the library, which holds the splash until it can draw. */
    private fun opensLibrary(intent: Intent): Boolean = pushTargetOf(intent) == null && intent.data == null &&
        app?.appContainer?.sessionStore?.isAuthenticated?.value == true

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openNotification(intent)
    }

    // Back from the settings of Android, or from the request of the permission: the server learns what changed.
    override fun onResume() {
        super.onResume()
        app?.onAppVisible()
    }

    // Built again for the next member: the printers read and write the cards of the one they were made for.
    override fun cardPrinting(): CardPrinting {
        val container = checkNotNull(app).appContainer
        val account = container.sessionStore.userId()?.let { "id/$it" }

        return printing?.takeIf { it.account == account }
            ?: CardPrinting(container.cardMediaRepository, account).also { printing = it }
    }

    private fun openNotification(intent: Intent) {
        pushTargetOf(intent)?.let { target -> rootViewModel.onAction(AppRootAction.OpenNotification(target)) }
    }
}
