package com.serenity.launcher

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableIntStateOf
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.serenity.launcher.data.model.LauncherSettings
import com.serenity.launcher.ui.navigation.LauncherNavGraph
import com.serenity.launcher.ui.theme.SerenityLauncherTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val homeRequest = mutableIntStateOf(0)

    private val container get() = (application as SerenityLauncherApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by container.settingsDataStore.settings
                .collectAsStateWithLifecycle(initialValue = LauncherSettings())
            SerenityLauncherTheme(
                themeMode = settings.themeMode,
                monochrome = settings.monochrome,
                fontMode = settings.fontMode,
                fontScale = settings.fontScale
            ) {
                LauncherNavGraph(homeRequest.intValue)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) homeRequest.intValue++
    }

    override fun onResume() {
        super.onResume()
        // When the phone is locked the launcher is paused (often just paused,
        // not stopped), so the next "unlock back to home" shows up as onResume
        // rather than onStart. If the screen went off since the last time we
        // handled this, the phone was locked & re-entered: advance the word —
        // this covers devices that drop ACTION_USER_PRESENT. The 10s dedupe
        // prevents a double advance when the broadcast also fired.
        if (container.screenOffDetected) {
            container.screenOffDetected = false
            container.appScope.launch {
                val enabled = container.settingsDataStore.settings.first().wordOfTheDayEnabled
                if (enabled) {
                    val word = container.wordOfTheDayRepository
                        .advanceWord(skipIfAdvancedWithinMs = RECENT_ADVANCE_MS)
                    Log.d(TAG, "Unlock fallback advanced word to: ${word?.word}")
                }
            }
        }
    }

    companion object {
        private const val TAG = "WordOfTheDay"
        private const val RECENT_ADVANCE_MS = 10_000L
    }
}