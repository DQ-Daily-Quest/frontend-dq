package com.dailyquest.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.R
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Rule
import org.junit.Test

class LanguageSettingsUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun resetLocale() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AppLocaleManager.setLocale(context, "ko")
    }

    @Test
    fun koreanToEnglishSwitchUpdatesMyMenuLabel() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        openMyScreenFromCatalog()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("myLanguage").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("myLanguage").performClick()
        compose.onNodeWithTag("languageScreen").assertIsDisplayed()
        compose.onNodeWithTag("languageEn").performClick()
        ensureOnMyScreenAfterLocaleApply()
        compose.onNodeWithTag("myLanguage").assertTextContains("Language")
    }

    @Test
    fun englishToKoreanSwitchUpdatesMyMenuLabel() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "en")
        openMyScreenFromCatalog()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("myLanguage").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("myLanguage").performClick()
        compose.onNodeWithTag("languageScreen").assertIsDisplayed()
        compose.onNodeWithTag("languageKo").performClick()
        ensureOnMyScreenAfterLocaleApply()
        compose.onNodeWithTag("myLanguage").assertTextContains(compose.activity.getString(R.string.language_settings_title))
    }

    @Test
    fun selectedLanguagePersistsAfterRecreate() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        openMyScreenFromCatalog()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("myLanguage").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("myLanguage").performClick()
        compose.onNodeWithTag("languageScreen").assertIsDisplayed()
        compose.onNodeWithTag("languageEn").performClick()
        ensureOnMyScreenAfterLocaleApply()
        compose.onNodeWithTag("myLanguage").assertTextContains("Language")

        compose.activityRule.scenario.recreate()

        val languageTitle = compose.activity.getString(R.string.language_settings_title)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(languageTitle).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("myLanguage").assertTextContains(languageTitle)
    }

    @Test
    fun loginScreenLanguageSwitcherCanChangeToEnglish() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AppLocaleManager.setLocale(context, "ko")
        val container = (compose.activity.application as DQApplication).container
        val previousProfile = (container.session.state.value as? SessionState.Authenticated)?.profile
        try {
            container.session.markUnauthenticated()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("loginLanguageButton").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("loginLanguageButton").assertIsDisplayed()

            compose.onNodeWithTag("loginLanguageButton").performClick()
            compose.onNodeWithTag("loginLanguageEn").performClick()

            compose.waitUntil(5_000) {
                AppLocaleManager.currentLocaleTag(context) == "en"
            }
            val loginAction = compose.activity.getString(R.string.auth_login_action)
            compose.waitUntil(5_000) { compose.onAllNodesWithText(loginAction).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(loginAction).assertIsDisplayed()
        } finally {
            if (previousProfile != null) container.session.markAuthenticated(previousProfile)
        }
    }

    @Test
    fun quickSwitcherAndLanguageSettingsStayInSync() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AppLocaleManager.setLocale(context, "ko")
        openMyScreenFromCatalog()
        compose.onNodeWithTag("quickLanguageButton").assertIsDisplayed()
        compose.onNodeWithTag("myCoin").assertIsDisplayed()

        compose.onNodeWithTag("quickLanguageButton").performClick()
        compose.onNodeWithTag("quickLanguageEn").performClick()
        ensureOnMyScreenAfterLocaleApply()

        compose.waitUntil(5_000) { AppLocaleManager.currentLocaleTag(context) == "en" }
        compose.onNodeWithTag("myLanguage").assertTextContains("Language")

        compose.onNodeWithTag("myLanguage").performClick()
        compose.onNodeWithTag("languageScreen").assertIsDisplayed()
        compose.onNodeWithTag("languageKo").performClick()
        ensureOnMyScreenAfterLocaleApply()

        compose.waitUntil(5_000) { AppLocaleManager.currentLocaleTag(context) == "ko" }
        compose.onNodeWithTag("myLanguage").assertTextContains(compose.activity.getString(R.string.language_settings_title))
    }

    /**
     * 앱 언어를 고른 적이 없으면 화면은 휴대폰 언어를 따른다. 메뉴도 같은 언어를 지금 언어로 보고, 다른 언어를 누르면 바뀐다.
     * (예전에는 영어 폰에서 메뉴가 "한국어"로 보여 한국어를 눌러도 바뀌지 않았다.)
     */
    @Test
    fun withNoChosenLanguageTheMenuFollowsThePhoneLanguageAndCanSwitch() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // 휴대폰 언어. Resources.getSystem()은 앞 테스트가 고른 앱 언어의 영향을 받을 수 있어 쓰지 않는다.
        val phone = if (androidx.core.app.LocaleManagerCompat.getSystemLocales(context)[0]?.language == "en") "en" else "ko"
        val other = if (phone == "en") "ko" else "en"
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
        }
        var seen = ""
        try {
            compose.waitUntil(10_000) {
                runCatching {
                    var ready = false
                    compose.activityRule.scenario.onActivity {
                        seen = "${it.resources.configuration.locales[0].language} ${it.lifecycle.currentState} app=${androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()}"
                        ready = it.resources.configuration.locales[0].language == phone && it.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.RESUMED
                    }
                    ready
                }.getOrElse { e -> seen = "error ${e.javaClass.simpleName}: ${e.message}"; false }
            }
        } catch (e: Throwable) {
            throw AssertionError("phone=$phone seen=$seen", e)
        }
        compose.waitForIdle()
        org.junit.Assert.assertEquals(phone, AppLocaleManager.currentLocaleTag(compose.activity))

        openMyScreenFromCatalog()
        compose.onNodeWithTag("quickLanguageButton").performClick()
        compose.onNodeWithTag(if (other == "ko") "quickLanguageKo" else "quickLanguageEn").performClick()
        compose.waitUntil(10_000) { AppLocaleManager.currentLocaleTag(context) == other }
        ensureOnMyScreenAfterLocaleApply()
        compose.onNodeWithTag("myLanguage").assertTextContains(if (other == "en") "Language" else "언어 설정")
    }

    private fun openMyScreenFromCatalog() {
        // Test app usually starts on Catalog route, but may already be on the main tab shell.
        if (compose.onAllNodesWithText("01").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("01").performClick()
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("mapRoomLabel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tabMy").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("myScreen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("myScreen").assertIsDisplayed()
        compose.onNodeWithTag("myScroll").performTouchInput { swipeUp() }
        compose.waitForIdle()
    }

    private fun backFromLanguageScreenToMy() {
        compose.activity.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("myScreen").assertIsDisplayed()
    }

    private fun ensureOnMyScreenAfterLocaleApply() {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("languageScreen").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("myScreen").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithTag("languageScreen").fetchSemanticsNodes().isNotEmpty()) {
            backFromLanguageScreenToMy()
        } else {
            compose.onNodeWithTag("myScreen").assertIsDisplayed()
        }
    }
}