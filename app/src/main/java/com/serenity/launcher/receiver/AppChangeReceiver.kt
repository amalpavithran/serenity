package com.serenity.launcher.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.serenity.launcher.SerenityLauncherApp
import kotlinx.coroutines.launch

class AppChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? SerenityLauncherApp ?: return
        app.container.appScope.launch {
            app.container.appRepository.refresh()
        }
    }
}