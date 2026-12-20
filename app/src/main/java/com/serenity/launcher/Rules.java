package com.serenity.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class Rules {
    final SharedPreferences prefs;
    Rules(Context context) { prefs = context.getSharedPreferences("serenity", Context.MODE_PRIVATE); }

    List<String> favorites() {
        String stored = prefs.getString("favorites", "");
        return stored.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(stored.split("\n")));
    }
    void saveFavorites(List<String> values) {
        prefs.edit().putString("favorites", String.join("\n", values)).apply();
    }

    record Rule(int mode, int days, int start, int end) {
        boolean blocks(LocalDateTime now) {
            if (mode == 1) return true;
            if (mode != 2) return false;
            int day = now.getDayOfWeek().getValue() - 1;
            int minute = now.getHour() * 60 + now.getMinute();
            if (start == end) return (days & (1 << day)) != 0;
            if (start < end) return (days & (1 << day)) != 0 && minute >= start && minute < end;
            return (minute >= start && (days & (1 << day)) != 0)
                || (minute < end && (days & (1 << ((day + 6) % 7))) != 0);
        }
        String summary() {
            if (mode == 0) return "Unrestricted";
            if (mode == 1) return "Always blocked";
            return time(start) + " – " + time(end) + " · " + Integer.bitCount(days) + " days/week";
        }
    }
    Rule get(String pkg) {
        String[] fields = prefs.getString("rule." + pkg, "0,127,540,1020").split(",");
        return new Rule(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]), Integer.parseInt(fields[3]));
    }
    void set(String pkg, Rule rule) {
        prefs.edit().putString("rule." + pkg, rule.mode()+","+rule.days()+","+rule.start()+","+rule.end()).apply();
    }
    boolean blocked(String pkg) { return get(pkg).blocks(LocalDateTime.now()); }
    static String time(int minute) { return String.format(java.util.Locale.ROOT, "%02d:%02d", minute/60, minute%60); }
}
