package com.serenity.launcher.domain.blocking

import com.serenity.launcher.data.ShortVideoPackages
import com.serenity.launcher.data.model.BlockSchedule

object BlockEvaluator {

    /**
     * Pure decision function for whether [packageName] must be blocked right now.
     * Deterministic and unit-testable; all runtime inputs are passed in.
     */
    fun decide(
        packageName: String,
        ownPackageName: String,
        blockedPackages: Set<String>,
        blockShortVideos: Boolean = false,
        shortVideoPackages: Set<String> = ShortVideoPackages.DEFAULT_DISTRACTOR_PACKAGES,
        shortsOnlyPackage: String? = null,
        shortsVisible: Boolean = false,
        usageMinutes: Int,
        timeLimits: Map<String, Int>,
        activeSchedules: List<BlockSchedule>,
        focusActive: Boolean,
        focusAllowlist: Set<String>,
        tempAllowedUntil: Long,
        nowMs: Long
    ): BlockDecision {
        // Own package is the launcher / overlay / settings: never block yourself.
        if (packageName in setOf(ownPackageName, "android", "com.android.systemui", "com.android.settings")) return BlockDecision.ALLOW

        // A package covered by the curated short-video list. When a single package
        // (YouTube) is in "Shorts only" mode, it is only covered while the Shorts
        // player is actually visible on screen; a plain manual block still wins.
        val shortsPresetApplies = nowMs >= tempAllowedUntil && blockShortVideos &&
            packageName in shortVideoPackages &&
            !(packageName == shortsOnlyPackage && !shortsVisible)

        val manualBlocked =
            if (shortsPresetApplies) blockedPackages + packageName
            else blockedPackages

        if (activeSchedules.any { appliesTo(it, packageName, manualBlocked) }) {
            return BlockDecision.block(BlockReason.SCHEDULE)
        }
        if (focusActive && packageName !in focusAllowlist) {
            return BlockDecision.block(BlockReason.FOCUS)
        }
        val limit = timeLimits[packageName]
        if (limit != null && usageMinutes >= limit) {
            return BlockDecision.block(BlockReason.LIMIT)
        }
        if (packageName in manualBlocked) {
            val blockedByShorts = shortsPresetApplies &&
                packageName == shortsOnlyPackage &&
                packageName !in blockedPackages
            return BlockDecision.block(if (blockedByShorts) BlockReason.SHORTS else BlockReason.MANUAL)
        }
        return BlockDecision.ALLOW
    }

    private fun appliesTo(schedule: BlockSchedule, packageName: String, blockedPackages: Set<String>): Boolean =
        if (schedule.appliesToPackages.isEmpty()) {
            packageName in blockedPackages
        } else {
            packageName in schedule.appliesToPackages
        }
}