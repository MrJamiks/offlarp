package com.jamik.offlarp

import android.content.Context
import java.time.LocalDate

class Store(context: Context) {
    private val p = context.getSharedPreferences("store", Context.MODE_PRIVATE)

    var dark: Boolean
        get() = p.getBoolean("dark", true)
        set(v) = p.edit().putBoolean("dark", v).apply()
    var order: Int
        get() = p.getInt("order", 0)
        set(v) = p.edit().putInt("order", v).apply()
    var speed: Float
        get() = p.getFloat("speed", 1f)
        set(v) = p.edit().putFloat("speed", v).apply()
    var limitMinutes: Int
        get() = p.getInt("limit", 0)
        set(v) = p.edit().putInt("limit", v).apply()
    var lastUri: String?
        get() = p.getString("lastUri", null)
        set(v) = p.edit().putString("lastUri", v).apply()
    var lastPosition: Long
        get() = p.getLong("lastPosition", 0L)
        set(v) = p.edit().putLong("lastPosition", v).apply()

    var botTokenOrLink: String
        get() = p.getString("botTokenOrLink", "").orEmpty()
        set(v) = p.edit().putString("botTokenOrLink", v.trim()).apply()
    var botChatFilter: String
        get() = p.getString("botChatFilter", "").orEmpty()
        set(v) = p.edit().putString("botChatFilter", v.trim()).apply()
    var useTelegramBot: Boolean
        get() = p.getBoolean("useTelegramBot", false)
        set(v) = p.edit().putBoolean("useTelegramBot", v).apply()

    var hidden: Set<String>
        get() = p.getStringSet("hidden", emptySet()).orEmpty().toSet()
        set(v) = p.edit().putStringSet("hidden", v).apply()
    val watched: Set<String>
        get() = p.getStringSet("watched", emptySet()).orEmpty().toSet()

    private fun day() = LocalDate.now().toString()

    fun secondsToday(): Int = if (p.getString("day", null) == day()) p.getInt("seconds", 0) else 0

    fun videosToday(): Int =
        if (p.getString("day", null) == day()) p.getStringSet("seen", emptySet()).orEmpty().size else 0

    fun addSecond(uri: String) {
        val same = p.getString("day", null) == day()
        val seen = if (same) p.getStringSet("seen", emptySet()).orEmpty() else emptySet()
        p.edit()
            .putString("day", day())
            .putInt("seconds", secondsToday() + 1)
            .putStringSet("seen", seen + uri)
            .putStringSet("watched", watched + uri)
            .apply()
    }
}
