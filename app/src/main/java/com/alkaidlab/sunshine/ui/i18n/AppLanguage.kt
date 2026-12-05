package com.alkaidlab.sunshine.ui.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Supported app locales. System default follows the device's current language. */
object AppLanguage {
    private const val PREFS = "app_preferences"
    private const val KEY_LANGUAGE = "app_language"

    data class Option(val tag: String, val label: String)

    val options = listOf(
        Option("system", "System default"),
        Option("en", "English"),
        Option("hi", "हिन्दी"),
        Option("es", "Español"),
        Option("zh-CN", "简体中文"),
        Option("fr", "Français"),
        Option("de", "Deutsch"),
        Option("pt-BR", "Português (Brasil)"),
        Option("ar", "العربية"),
        Option("ja", "日本語"),
        Option("ko", "한국어"),
        Option("ru", "Русский"),
        Option("id", "Bahasa Indonesia"),
        Option("bn", "বাংলা"),
    )

    fun selectedTag(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_LANGUAGE, "system") ?: "system"

    fun set(context: Context, tag: String) {
        require(options.any { it.tag == tag }) { "Unsupported app language: $tag" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANGUAGE, tag).apply()
    }

    fun activeLanguageTag(context: Context): String {
        val selected = selectedTag(context)
        return if (selected != "system") selected else {
            val locales = context.resources.configuration.locales
            if (locales.isEmpty) Locale.getDefault().toLanguageTag() else locales[0].toLanguageTag()
        }
    }

    fun wrap(base: Context): Context {
        val selected = selectedTag(base)
        if (selected == "system") return base
        val locale = Locale.forLanguageTag(selected)
        val configuration = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(configuration)
    }
}
