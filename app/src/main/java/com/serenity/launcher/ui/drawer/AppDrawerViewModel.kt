package com.serenity.launcher.ui.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.serenity.launcher.SerenityLauncherApp
import com.serenity.launcher.data.filterAndSortApps
import com.serenity.launcher.data.model.AppInfo
import com.serenity.launcher.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppDrawerViewModel(private val container: AppContainer) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val allApps = container.getAppListUseCase.allApps()

    val apps: StateFlow<List<AppInfo>> = combine(allApps, _query) { apps, q ->
        filterAndSortApps(apps, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun toggleFavorite(packageName: String) {
        viewModelScope.launch {
            container.toggleFavoriteUseCase(packageName)
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            container.hideAppUseCase(packageName)
        }
    }

    fun setCustomLabel(packageName: String, label: String?) {
        viewModelScope.launch {
            container.settingsDataStore.setCustomLabel(packageName, label)
        }
    }

    fun launchApp(app: AppInfo) {
        viewModelScope.launch { container.launchAppUseCase(app) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as SerenityLauncherApp
                AppDrawerViewModel(app.container)
            }
        }
    }
}