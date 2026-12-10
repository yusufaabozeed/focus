package com.example.focuslock

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FocusPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("focus_lock_prefs", Context.MODE_PRIVATE)

    var isSessionActive: Boolean
        get() = prefs.getBoolean("session_active", false)
        set(value) = prefs.edit().putBoolean("session_active", value).apply()

    var sessionEndMillis: Long
        get() = prefs.getLong("session_end_millis", 0L)
        set(value) = prefs.edit().putLong("session_end_millis", value).apply()

    var sessionSubject: String
        get() = prefs.getString("session_subject", "جلسة مذاكرة") ?: "جلسة مذاكرة"
        set(value) = prefs.edit().putString("session_subject", value).apply()

    var strictMode: Boolean
        get() = prefs.getBoolean("strict_mode", true)
        set(value) = prefs.edit().putBoolean("strict_mode", value).apply()

    var enableDnd: Boolean
        get() = prefs.getBoolean("enable_dnd", true)
        set(value) = prefs.edit().putBoolean("enable_dnd", value).apply()

    var enableBrownNoise: Boolean
        get() = prefs.getBoolean("enable_brown_noise", false)
        set(value) = prefs.edit().putBoolean("enable_brown_noise", value).apply()

    var totalSessionsCompleted: Int
        get() = prefs.getInt("total_sessions", 0)
        set(value) = prefs.edit().putInt("total_sessions", value).apply()

    var todayFocusedMinutes: Int
        get() {
            val today = todayKey()
            val savedDate = prefs.getString("last_stat_date", "")
            return if (savedDate == today) prefs.getInt("today_minutes", 0) else 0
        }
        set(value) {
            prefs.edit()
                .putString("last_stat_date", todayKey())
                .putInt("today_minutes", value)
                .apply()
        }

    fun recordCompletedSession(minutes: Int) {
        todayFocusedMinutes = todayFocusedMinutes + minutes
        totalSessionsCompleted = totalSessionsCompleted + 1
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
