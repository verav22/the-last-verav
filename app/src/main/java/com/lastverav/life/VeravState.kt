package com.lastverav.life

import android.content.Context
import android.content.SharedPreferences

/** His persistent condition and the user's settings. Plain SharedPreferences: tiny, offline, survives reboots. */
class VeravState private constructor(private val p: SharedPreferences) {

    var energy: Float
        get() = p.getFloat("energy", 0.6f)
        set(v) = p.edit().putFloat("energy", v.coerceIn(0f, 1f)).apply()

    /** Rises when poked, decays by itself. */
    var annoyance: Float
        get() = p.getFloat("annoyance", 0f)
        set(v) = p.edit().putFloat("annoyance", v.coerceIn(0f, 1f)).apply()

    var asleep: Boolean
        get() = p.getBoolean("asleep", false)
        set(v) = p.edit().putBoolean("asleep", v).apply()

    var lastScene: String
        get() = p.getString("lastScene", "") ?: ""
        set(v) = p.edit().putString("lastScene", v).apply()

    var lastMessageAt: Long
        get() = p.getLong("lastMessageAt", 0L)
        set(v) = p.edit().putLong("lastMessageAt", v).apply()

    /** Taps in quick succession: 1st, 2nd ("what. again."), 3rd... */
    var pokeStreak: Int
        get() = p.getInt("pokeStreak", 0)
        set(v) = p.edit().putInt("pokeStreak", v).apply()

    var lastPokeAt: Long
        get() = p.getLong("lastPokeAt", 0L)
        set(v) = p.edit().putLong("lastPokeAt", v).apply()

    private var lastAgedAt: Long
        get() = p.getLong("lastAgedAt", 0L)
        set(v) = p.edit().putLong("lastAgedAt", v).apply()

    // ---- settings ----
    var clearBackground: Boolean
        get() = p.getBoolean("clearBackground", false)
        set(v) = p.edit().putBoolean("clearBackground", v).apply()

    /** 0 = miserable (default), 1 = mildly okay. Never happy. */
    var mood: Int
        get() = p.getInt("mood", 0)
        set(v) = p.edit().putInt("mood", v.coerceIn(0, 1)).apply()

    /** Headphones on: music genuinely lifts his mood a bit. */
    var headphones: Boolean
        get() = p.getBoolean("headphones", false)
        set(v) = p.edit().putBoolean("headphones", v).apply()

    /** 0 = never, 1 = rarely, 2 = sometimes, 3 = often, 4 = won't shut up */
    var talkativeness: Int
        get() = p.getInt("talk2", 2)
        set(v) = p.edit().putInt("talk2", v.coerceIn(0, 4)).apply()

    /** 0 = never, 1 = sometimes, 2 = often, 3 = like a chimney */
    var smokiness: Int
        get() = p.getInt("smokiness", 2)
        set(v) = p.edit().putInt("smokiness", v.coerceIn(0, 3)).apply()

    /** When "clean up his ashes" was last pressed: the wallpaper clears and doesn't scatter old butts for a while. */
    var ashClearedAt: Long
        get() = p.getLong("ashClearedAt", 0L)
        set(v) = p.edit().putLong("ashClearedAt", v).apply()

    /** The sky in his window after you texted him good night (moon) or good morning (sun). */
    var sky: Int
        get() = p.getInt("sky", 0)
        set(v) = p.edit().putInt("sky", v).apply()

    /** When you last texted him (wall clock). The wallpaper shows the window when this changes. */
    var textedAt: Long
        get() = p.getLong("textedAt", 0L)
        set(v) = p.edit().putLong("textedAt", v).apply()

    /** What you last texted him; the wallpaper Verav answers it too when you go back to the home screen. */
    var lastText: String
        get() = p.getString("lastText", "") ?: ""
        set(v) = p.edit().putString("lastText", v).apply()

    /** When you last texted good night or good morning. */
    var skyAt: Long
        get() = p.getLong("skyAt", 0L)
        set(v) = p.edit().putLong("skyAt", v).apply()

    /** The moon or sun stays in the window for 10 hours after you said good night / good morning. */
    fun skyNow(now: Long = System.currentTimeMillis()): Int = if (now - skyAt < 10 * 3600_000L) sky else 0

    /** The last "clean up the ashes" the wallpaper has finished fading away. */
    var ashHandledAt: Long
        get() = p.getLong("ashHandledAt", 0L)
        set(v) = p.edit().putLong("ashHandledAt", v).apply()

    /** When you asked him to clean the graffiti off; pieces sprayed before this get scrubbed off one by one. */
    var graffitiCleanAt: Long
        get() = p.getLong("graffitiCleanAt", 0L)
        set(v) = p.edit().putLong("graffitiCleanAt", v).apply()

    /** Graffiti on his wall, serialized by GraffitiLayer. */
    var graffiti: String
        get() = p.getString("graffiti", "") ?: ""
        set(v) = p.edit().putString("graffiti", v).apply()

    /** Ash piles and butts left on the wallpaper, serialized by AshLayer. */
    var ash: String
        get() = p.getString("ash", "") ?: ""
        set(v) = p.edit().putString("ash", v).apply()

    /** Let time pass: awake he gets more tired, asleep he recovers, annoyance fades. */
    fun age(now: Long) {
        val last = lastAgedAt
        lastAgedAt = now
        if (last == 0L) return
        val hours = ((now - last).coerceIn(0L, 12L * 3_600_000L)) / 3_600_000f
        energy += if (asleep) 0.2f * hours else -0.06f * hours
        annoyance *= Math.pow(0.5, hours * 60.0 / 8.0).toFloat() // half-life 8 minutes
    }

    companion object {
        fun of(context: Context) =
            VeravState(context.applicationContext.getSharedPreferences("verav", Context.MODE_PRIVATE))
    }
}
