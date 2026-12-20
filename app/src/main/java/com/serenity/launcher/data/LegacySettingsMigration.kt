package com.serenity.launcher.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.serenity.launcher.data.model.BlockSchedule
import java.time.DayOfWeek

/** Imports the 0.1.0 preview settings once, before any new preferences are read. */
internal class LegacySettingsMigration(context: Context) : DataMigration<Preferences> {
    private val legacy = context.getSharedPreferences("serenity", Context.MODE_PRIVATE)
    private val migrated = booleanPreferencesKey("preview_migrated")

    override suspend fun shouldMigrate(currentData: Preferences) = currentData[migrated] != true

    override suspend fun migrate(currentData: Preferences): Preferences {
        val result = currentData.toMutablePreferences()
        val favorites = stringPreferencesKey("favorite_order")
        val blocked = stringPreferencesKey("blocked_packages")
        val schedules = stringPreferencesKey("schedules")
        if (result[favorites] == null) {
            result[favorites] = JsonCodec.encodeStringSet(
                legacy.getString("favorites", "").orEmpty().lineSequence().filter { it.isNotBlank() }.toSet()
            )
        }
        val imported = parsePreviewRules(legacy.all)
        if (result[blocked] == null) result[blocked] = JsonCodec.encodeStringSet(imported.first)
        if (result[schedules] == null) result[schedules] = JsonCodec.encodeSchedules(imported.second)
        result[migrated] = true
        return result
    }

    override suspend fun cleanUp() = Unit
}

internal fun parsePreviewRules(values: Map<String, *>): Pair<Set<String>, List<BlockSchedule>> {
    val blocked = mutableSetOf<String>()
    val schedules = mutableListOf<BlockSchedule>()
    for ((key, raw) in values) {
        if (!key.startsWith("rule.") || raw !is String) continue
        val pkg = key.removePrefix("rule.")
        val fields = raw.split(',').map { it.toIntOrNull() }
        if (fields.size != 4 || fields.any { it == null }) continue
        val (mode, mask, start, end) = fields.map { it!! }
        if (mode == 1) blocked.add(pkg)
        else if (mode == 2 && start in 0..1439 && end in 0..1439) {
            val days = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
            if (days.isNotEmpty()) schedules.add(
                BlockSchedule("preview-$pkg", pkg, if (start == end) 0 else start,
                    if (start == end) 0 else end, days, setOf(pkg))
            )
        }
    }
    return blocked to schedules
}
