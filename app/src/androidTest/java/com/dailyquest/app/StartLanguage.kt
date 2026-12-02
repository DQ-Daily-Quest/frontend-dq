package com.dailyquest.app

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.data.settings.AppLocaleManager

/**
 * 휴대폰 언어와 관계없이 화면을 [tag]("ko"/"en")로 연다. 글자로 화면을 찾는 테스트가 시작할 때 부른다.
 * 언어가 바뀌면 화면이 저절로 다시 열리므로, 다시 열릴 때까지 기다리기만 한다(직접 다시 열면 부딪힌다).
 */
fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.startInLanguage(tag: String) {
    AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, tag)
    waitUntil(10_000) {
        runCatching {
            var ready = false
            activityRule.scenario.onActivity {
                ready = it.resources.configuration.locales[0].language == tag && it.lifecycle.currentState == Lifecycle.State.RESUMED
            }
            ready
        }.getOrDefault(false)
    }
    waitForIdle()
}
