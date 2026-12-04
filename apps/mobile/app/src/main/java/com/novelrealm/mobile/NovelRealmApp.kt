package com.novelrealm.mobile

import android.app.Application
import androidx.work.Configuration
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.novelrealm.mobile.app.notify.delivery.PushComponents
import com.novelrealm.mobile.app.notify.delivery.PushComponentsOwner
import com.novelrealm.mobile.di.AppContainer
import com.novelrealm.mobile.di.AppContainerOwner

class NovelRealmApp : Application(), AppContainerOwner, PushComponentsOwner, Configuration.Provider {
    override lateinit var appContainer: AppContainer
        private set

    override lateinit var pushComponents: PushComponents
        private set

    // The manifest removes the default initializer of WorkManager, which would build the workers by reflection: it
    // initializes on demand from here, with the factory that gives them what they need.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(pushComponents.workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        initializeFirebase()
        appContainer = AppContainer(this)
        pushComponents = with(appContainer) {
            PushComponents(
                context = this@NovelRealmApp,
                session = sessionStore,
                notifications = notificationRepository,
                store = pushStore,
                devices = pushDeviceRepository,
                scope = appScope,
            )
        }

        pushComponents.start()
    }

    /**
     * Firebase from the values of BuildConfig, as the google-services plugin would from its JSON file, which the app
     * does without; the manifest removes the provider that would try first. A build with a blank value has no push.
     */
    private fun initializeFirebase() {
        val values = listOf(
            BuildConfig.FIREBASE_PROJECT_ID,
            BuildConfig.FIREBASE_APPLICATION_ID,
            BuildConfig.FIREBASE_API_KEY,
            BuildConfig.FIREBASE_SENDER_ID,
        )

        if (values.any { it.isBlank() } || FirebaseApp.getApps(this).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setApplicationId(BuildConfig.FIREBASE_APPLICATION_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
            .build()

        FirebaseApp.initializeApp(this, options)
    }
}
