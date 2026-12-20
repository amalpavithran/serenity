package com.serenity.launcher.domain.blocking

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import com.serenity.launcher.data.ForegroundUsageTracker
import com.serenity.launcher.data.SettingsDataStore
import com.serenity.launcher.data.ShortVideoPackages
import com.serenity.launcher.data.UsageStatsRepository
import com.serenity.launcher.data.model.GraceMode
import com.serenity.launcher.data.model.LauncherSettings
import com.serenity.launcher.domain.focus.FocusController
import com.serenity.launcher.FocusService
import com.serenity.launcher.ui.block.BlockOverlayActivity
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Decides when to intervene. Consumes the foreground package stream from
 * [ForegroundUsageTracker] together with the latest settings and, when a
 * decision says block, launches the [BlockOverlayActivity] (if "Display over
 * other apps" is granted) or bounces the user home via the accessibility
 * service as a fallback.
 */
class AppBlocker(
    private val context: Context,
    private val appScope: CoroutineScope,
    private val tracker: ForegroundUsageTracker,
    private val settingsDataStore: SettingsDataStore,
    private val focusController: FocusController
) {

    private val ownPackageName = context.packageName
    private val usageStats = UsageStatsRepository(context)
    private val tempAllow = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val unlockGrace = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val overlayVisible = AtomicBoolean(false)

    @Volatile
    private var accessibilityService: FocusService? = null

    private val evaluationTick = MutableStateFlow(0L)

    /** Whether the Shorts player is on screen (fed by the accessibility service). */
    private val shortsVisible = MutableStateFlow(false)

    @Volatile
    private var shortsOnlyEnabled = false

    init {
        appScope.launch {
            while (appScope.isActive) {
                delay(30_000)
                evaluationTick.value = System.currentTimeMillis()
            }
        }
        appScope.launch {
            combine(
                settingsDataStore.settings,
                tracker.currentForeground,
                evaluationTick,
                shortsVisible
            ) { settings, foreground, tick, shorts ->
                Quads(settings, foreground, tick, shorts)
            }.collect { (settings, foreground, _, shortsOnScreen) ->
                evaluate(settings, foreground, shortsOnScreen)
            }
        }
    }

    fun connectAccessibility(service: FocusService) {
        accessibilityService = service
    }

    fun disconnectAccessibility() {
        accessibilityService = null
    }

    fun onOverlayShown() {
        overlayVisible.set(true)
    }

    fun onOverlayClosed() {
        overlayVisible.set(false)
    }

    fun grantTemporaryAccess(packageName: String, minutes: Int) {
        if (minutes > 0) {
            tempAllow[packageName] = System.currentTimeMillis() + minutes * 60_000L
        }
        onOverlayClosed()
    }

    fun grantTemporaryAccessUntilUnlock(packageName: String) {
        unlockGrace += packageName
        onOverlayClosed()
    }

    /** Fed by accessibility-driven Shorts detection. */
    fun onShortsVisibility(visible: Boolean) {
        shortsVisible.value = visible
    }

    fun updateShortsOnly(enabled: Boolean) {
        shortsOnlyEnabled = enabled
    }

    fun isShortsOnlyEnabled(): Boolean = shortsOnlyEnabled

    /** Clears every pending "Use anyway" grace window. Invoked on device unlock. */
    fun clearGracePeriods() {
        tempAllow.clear()
        unlockGrace.clear()
    }

    private fun decision(settings: LauncherSettings, foreground: String, shortsOnScreen: Boolean): BlockDecision {
        val nowMs = System.currentTimeMillis()
        val now = LocalDateTime.now()
        val focusSession = focusController.session.value
        return BlockEvaluator.decide(
            packageName = foreground,
            ownPackageName = ownPackageName,
            blockedPackages = settings.blockedPackages,
            blockShortVideos = settings.blockShortVideos,
            shortVideoPackages = settings.shortVideoPackages,
            shortsOnlyPackage = if (settings.youtubeShortsOnly) ShortVideoPackages.YOUTUBE else null,
            shortsVisible = shortsOnScreen,
            usageMinutes = if (foreground in settings.timeLimits && usageStats.hasUsageAccess()) {
                maxOf(tracker.minutesUsedToday(foreground), usageStats.minutesUsedTodayByPackage()[foreground] ?: 0)
            } else tracker.minutesUsedToday(foreground),
            timeLimits = settings.timeLimits,
            activeSchedules = settings.schedules.filter { ScheduleEvaluator.isActiveAt(now, it) },
            focusActive = focusSession.blocking,
            focusAllowlist = settings.favoritePackages.toSet(),
            tempAllowedUntil = if (foreground in unlockGrace) Long.MAX_VALUE else tempAllow[foreground] ?: 0L,
            nowMs = nowMs
        )
    }

    /** Enforce launcher-originated opens even before accessibility is enabled. */
    suspend fun interceptLaunch(packageName: String): Boolean {
        val settings = settingsDataStore.settings.first()
        val decision = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { decision(settings, packageName, false) }
        if (!decision.shouldBlock) return false
        showBlock(settings, packageName, decision)
        return true
    }

    private fun evaluate(settings: LauncherSettings, foreground: String?, shortsOnScreen: Boolean) {
        shortsOnlyEnabled = settings.youtubeShortsOnly
        if (foreground == null || foreground == ownPackageName) return
        val decision = decision(settings, foreground, shortsOnScreen)
        if (!decision.shouldBlock || overlayVisible.get()) return
        if (Settings.canDrawOverlays(context)) {
            showBlock(settings, foreground, decision)
        } else {
            accessibilityService?.goHome()
        }
    }

    private fun showBlock(settings: LauncherSettings, foreground: String, decision: BlockDecision) {
        if (!overlayVisible.compareAndSet(false, true)) return
        val label = settings.customLabels[foreground] ?: appLabel(foreground)
        val intent = BlockOverlayActivity.newIntent(
            context = context,
            packageName = foreground,
            label = label,
            reason = decision.reason!!,
            graceUntilUnlock = settings.shortVideoGraceMode == GraceMode.UNLOCK,
            graceMinutes = settings.shortVideoGraceMinutes
        )
        runCatching { context.startActivity(intent) }.onFailure { overlayVisible.set(false) }
    }

    private fun appLabel(packageName: String): String = runCatching {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info)?.toString() ?: packageName
    }.getOrDefault(packageName)

}

private data class Quads(
    val settings: LauncherSettings,
    val foreground: String?,
    val tick: Long,
    val shortsVisible: Boolean
)