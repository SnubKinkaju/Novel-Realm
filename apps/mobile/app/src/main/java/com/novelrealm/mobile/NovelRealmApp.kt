package com.novelrealm.mobile

import android.app.Application
import com.novelrealm.mobile.di.AppContainer
import com.novelrealm.mobile.di.AppContainerOwner

class NovelRealmApp : Application(), AppContainerOwner {
    override lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
