package com.serenity.launcher.ui.home

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.serenity.launcher.SerenityLauncherApp
import com.serenity.launcher.data.model.AppInfo
import com.serenity.launcher.data.model.WordEntry
import com.serenity.launcher.domain.focus.FocusSession
import com.serenity.launcher.FocusService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HomeViewModel(private val app: SerenityLauncherApp) : ViewModel() {

    private val container = app.container

    val favorites: StateFlow<List<AppInfo>> = container.getAppListUseCase.favorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _currentTime = MutableStateFlow(System.currentTimeMillis())
    val currentTime: StateFlow<Long> = _currentTime.asStateFlow()

    private val _isDefaultHome = MutableStateFlow(false)
    val isDefaultHome: StateFlow<Boolean> = _isDefaultHome.asStateFlow()

    val focusSession: StateFlow<FocusSession> = container.focusController.session
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusSession())

    val currentWord: StateFlow<WordEntry?> = combine(
        container.settingsDataStore.settings,
        container.wordOfTheDayRepository.currentWord()
    ) { settings, word ->
        if (settings.wordOfTheDayEnabled) word else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        recheckDefaultHome()
        viewModelScope.launch {
            val enabled = container.settingsDataStore.settings.first().wordOfTheDayEnabled
            if (enabled && container.wordOfTheDayRepository.currentStoredEntry() == null) {
                container.wordOfTheDayRepository.advanceWord()
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _currentTime.value = System.currentTimeMillis()
                delay(1_000)
            }
        }
    }

    fun recheckDefaultHome() {
        _isDefaultHome.value = isDefaultLauncher(app)
    }

    fun openHomeSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_HOME_SETTINGS)
        } else {
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        }
        startActivityFromApp(intent)
    }

    fun launchClock() {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        if (intent.resolveActivity(app.packageManager) != null) {
            startActivityFromApp(intent)
        }
    }

    fun launchApp(app: AppInfo) {
        viewModelScope.launch { container.launchAppUseCase(app) }
    }

    fun moveFavorite(packageName: String, offset: Int) {
        viewModelScope.launch { container.settingsDataStore.moveFavorite(packageName, offset) }
    }

    fun removeFavorite(packageName: String) {
        viewModelScope.launch { container.settingsDataStore.setFavorite(packageName, false) }
    }

    fun openNotificationShade() {
        FocusService.openNotificationShadeIfAvailable()
    }

    fun lockScreen() {
        FocusService.lockScreenIfAvailable()
    }

    fun pauseFocus() = container.focusController.pause()

    fun resumeFocus() = container.focusController.resume()

    fun stopFocus() = container.focusController.stop()

    private fun startActivityFromApp(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as SerenityLauncherApp
                HomeViewModel(app)
            }
        }
    }
}

private fun isDefaultLauncher(context: Context): Boolean {
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolveInfo = context.packageManager.resolveActivity(
        homeIntent,
        PackageManager.MATCH_DEFAULT_ONLY
    )
    return resolveInfo?.activityInfo?.packageName == context.packageName
}