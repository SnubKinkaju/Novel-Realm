package com.novelrealm.mobile

import android.app.Application
import com.novelrealm.mobile.di.ServiceLocator

class NovelRealmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
    }
}
