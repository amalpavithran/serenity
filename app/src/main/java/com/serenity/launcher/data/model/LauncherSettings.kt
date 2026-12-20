package com.serenity.launcher.data.model

data class LauncherSettings(
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: List<String> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val blockedPackages: Set<String> = emptySet(),
    val blockShortVideos: Boolean = false,
    val shortVideoPackages: Set<String> = emptySet(),
    val youtubeShortsOnly: Boolean = false,
    val shortVideoGraceMode: GraceMode = GraceMode.UNLOCK,
    val shortVideoGraceMinutes: Int = 2,
    val timeLimits: Map<String, Int> = emptyMap(),
    val schedules: List<BlockSchedule> = emptyList(),
    val mutedNotifications: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val fontMode: FontMode = FontMode.SYSTEM,
    val fontScale: Float = 1.0f,
    val monochrome: Boolean = true,
    val wordOfTheDayEnabled: Boolean = false,
    val focusDurationMinutes: Int = 25
)