package com.serenity.launcher.domain.usecases

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import com.serenity.launcher.data.model.AppInfo
import com.serenity.launcher.domain.blocking.AppBlocker

class LaunchAppUseCase(private val context: Context, private val appBlocker: AppBlocker) {

    suspend operator fun invoke(packageName: String): Boolean = launch(packageName, null, null)

    suspend operator fun invoke(app: AppInfo): Boolean =
        launch(app.packageName, app.user, app.component)

    private suspend fun launch(packageName: String, user: android.os.UserHandle?, component: android.content.ComponentName?): Boolean {
        if (appBlocker.interceptLaunch(packageName)) return false
        if (user != null && component != null) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
                ?: return false
            return runCatching {
                launcherApps.startMainActivity(component, user, null, null)
            }.isSuccess
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launchIntent) }.isSuccess
    }
}