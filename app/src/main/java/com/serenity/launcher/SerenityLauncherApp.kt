package com.serenity.launcher

import android.app.Application
import com.serenity.launcher.di.AppContainer
import kotlinx.coroutines.launch

class SerenityLauncherApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.appScope.launch {
            container.appRepository.refresh()
        }
    }
}