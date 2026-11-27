package com.safeguard.trustnet.utils

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Language support: English ("en"), Hindi ("hi") and Hinglish ("hi-Latn").
 * Strings live in values/, values-hi/ and values-b+hi+Latn/.
 */
object LocaleHelper {

    const val LANG_ENGLISH = "en"
    const val LANG_HINDI = "hi"
    const val LANG_HINGLISH = "hi-Latn"

    /** Saves the choice and applies it to the whole app (activities recreate automatically). */
    fun applyLanguage(context: Context, tag: String) {
        AppPreferences.setLanguageTag(context, tag)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /** Which of the three languages is currently active. */
    fun currentTag(context: Context): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            return tagFromLocale(appLocales[0])
        }
        val saved = AppPreferences.getLanguageTag(context)
        if (saved.isNotEmpty()) return saved
        return tagFromLocale(Locale.getDefault())
    }

    private fun tagFromLocale(locale: Locale?): String {
        if (locale == null) return LANG_ENGLISH
        return when {
            locale.language == "hi" && locale.script == "Latn" -> LANG_HINGLISH
            locale.language == "hi" -> LANG_HINDI
            else -> LANG_ENGLISH
        }
    }

    /**
     * Context that uses the saved language. Needed for places that do NOT go through an
     * AppCompat activity (widget, background code) on Android 12 and below.
     */
    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return context   // Android handles per-app language itself
        val tag = AppPreferences.getLanguageTag(context)
        if (tag.isEmpty()) return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(config)
    }

    fun getString(context: Context, @StringRes resId: Int, vararg args: Any): String {
        val localized = wrap(context)
        return if (args.isEmpty()) localized.getString(resId) else localized.getString(resId, *args)
    }
}
