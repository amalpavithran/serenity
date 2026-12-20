package com.serenity.launcher.di

import android.content.Context
import com.serenity.launcher.data.AppRepository
import com.serenity.launcher.data.DictionaryApi
import com.serenity.launcher.data.ForegroundUsageTracker
import com.serenity.launcher.data.SettingsDataStore
import com.serenity.launcher.data.UsageStatsRepository
import com.serenity.launcher.data.WordDictionary
import com.serenity.launcher.data.WordOfTheDayStore
import com.serenity.launcher.domain.blocking.AppBlocker
import com.serenity.launcher.domain.focus.FocusController
import com.serenity.launcher.domain.usecases.GetAppListUseCase
import com.serenity.launcher.domain.usecases.HideAppUseCase
import com.serenity.launcher.domain.usecases.LaunchAppUseCase
import com.serenity.launcher.domain.usecases.ToggleFavoriteUseCase
import com.serenity.launcher.domain.WordOfTheDayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Set while the screen is off (or was recently off). When the launcher
     * re-shows afterwards the word-of-the-day advances — a fallback for OEMs
     * that do not deliver ACTION_USER_PRESENT.
     */
    @Volatile
    var screenOffDetected = false

    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext)

    val appRepository: AppRepository = AppRepository(appContext, settingsDataStore)

    val usageStatsRepository: UsageStatsRepository = UsageStatsRepository(appContext)

    val focusController: FocusController = FocusController(appContext, appScope)

    val foregroundUsageTracker: ForegroundUsageTracker =
        ForegroundUsageTracker(appContext.packageName, settingsDataStore, appScope)

    val appBlocker: AppBlocker = AppBlocker(
        appContext,
        appScope,
        foregroundUsageTracker,
        settingsDataStore,
        focusController
    )

    val getAppListUseCase: GetAppListUseCase = GetAppListUseCase(appRepository)

    val toggleFavoriteUseCase: ToggleFavoriteUseCase = ToggleFavoriteUseCase(settingsDataStore)

    val hideAppUseCase: HideAppUseCase = HideAppUseCase(settingsDataStore)

    val launchAppUseCase: LaunchAppUseCase = LaunchAppUseCase(appContext, appBlocker)

    val wordDictionary: WordDictionary = WordDictionary(appContext)

    val dictionaryApi: DictionaryApi = DictionaryApi()

    val wordOfTheDayStore: WordOfTheDayStore = WordOfTheDayStore(appContext)

    val wordOfTheDayRepository: WordOfTheDayRepository = WordOfTheDayRepository(
        dictionary = wordDictionary,
        api = dictionaryApi,
        store = wordOfTheDayStore
    )
}