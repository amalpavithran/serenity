package com.serenity.launcher.domain.usecases

import com.serenity.launcher.data.AppRepository
import com.serenity.launcher.data.model.AppInfo
import kotlinx.coroutines.flow.Flow

class GetAppListUseCase(private val repository: AppRepository) {

    fun allApps(): Flow<List<AppInfo>> = repository.allApps

    fun favorites(): Flow<List<AppInfo>> = repository.favorites
}