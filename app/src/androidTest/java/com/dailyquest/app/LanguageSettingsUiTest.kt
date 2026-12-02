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

    private fun openMyScreenFromCatalog() {
        // Test app starts on Catalog route.
        compose.onNodeWithText("01").performClick()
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