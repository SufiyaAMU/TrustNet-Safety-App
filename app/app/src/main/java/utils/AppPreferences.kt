package com.safeguard.trustnet.utils

import android.content.Context
import android.content.SharedPreferences

/**
 * Small wrapper around SharedPreferences for the user's app settings.
 * (Login data stays in AuthManager, database data stays in Room - nothing is moved or deleted.)
 */
object AppPreferences {

    private const val FILE_NAME = "TrustNetPrefs"
    private const val KEY_TRACKING = "tracking_enabled"
    private const val KEY_SHAKE = "shake_enabled"
    private const val KEY_VIBRATION = "countdown_vibration"
    private const val KEY_LANGUAGE = "language_tag"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun isTrackingEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TRACKING, true)

    fun setTrackingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TRACKING, enabled).apply()
    }

    fun isShakeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHAKE, false)

    fun setShakeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHAKE, enabled).apply()
    }

    fun isVibrationEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VIBRATION, true)

    fun setVibrationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    /** "" = nothing chosen yet, otherwise "en", "hi" or "hi-Latn" (Hinglish). */
    fun getLanguageTag(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, "") ?: ""

    fun setLanguageTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, tag).apply()
    }
}
