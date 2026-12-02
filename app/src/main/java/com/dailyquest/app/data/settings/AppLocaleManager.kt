package com.dailyquest.app.data.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** 앱 안 언어 선택(한국어/영어)을 저장·적용한다. 시스템 언어와 독립적으로 유지한다. */
object AppLocaleManager {
    private const val PREFS = "dq_settings"
    private const val KEY_APP_LOCALE = "app_locale"
    private const val KO = "ko"
    private const val EN = "en"

    val supportedTags: Set<String> = setOf(KO, EN)

    fun applySaved(context: Context) {
        val tag = normalize(loadSavedTag(context))
        apply(tag)
    }

    fun setLocale(context: Context, languageTag: String) {
        val tag = normalize(languageTag)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_APP_LOCALE, tag).apply()
        apply(tag)
    }

    fun currentLocaleTag(context: Context): String {
        val app = AppCompatDelegate.getApplicationLocales()
        if (!app.isEmpty) {
            val tag = normalize(app[0]?.toLanguageTag())
            return tag
        }
        return normalize(loadSavedTag(context))
    }

    private fun loadSavedTag(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_APP_LOCALE, KO)

    private fun normalize(tag: String?): String {
        val raw = tag?.trim().orEmpty()
        if (raw.isEmpty()) return KO
        val exact = raw.lowercase(Locale.ROOT)
        if (exact in supportedTags) return exact
        val language = Locale.forLanguageTag(raw).language.lowercase(Locale.ROOT)
        return if (language in supportedTags) language else KO
    }

    private fun apply(tag: String) {
        // Keep app language independent from system locale: KO and EN are both explicit app locales.
        val locales = LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }
}