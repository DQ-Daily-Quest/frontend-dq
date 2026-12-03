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

    /**
     * 지금 화면 언어("ko"/"en"). 언어 메뉴의 체크 표시와 "이미 그 언어인지" 판단에 쓴다.
     * 앱 언어를 고른 적이 없으면 화면은 휴대폰 언어를 따른다(Android 13 이상에서는 앱이 시작할 때 [applySaved]가 적용되지 않는다).
     * 이때 저장된 기본값(ko)을 돌려주면 영어 폰에서 화면은 영어인데 메뉴는 한국어로 보이고 한국어를 눌러도 바뀌지 않으므로, 실제 화면 언어를 돌려준다.
     * 영어 글은 values-en에만 있으므로 영어가 아니면(일본어 폰 등) 화면은 한국어다.
     */
    fun currentLocaleTag(context: Context): String {
        val app = AppCompatDelegate.getApplicationLocales()
        if (!app.isEmpty) return normalize(app[0]?.toLanguageTag())
        return if (context.resources.configuration.locales[0]?.language == EN) EN else KO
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