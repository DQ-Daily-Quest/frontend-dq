package com.dailyquest.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.dailyquest.app.data.settings.AppText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** 서버 요청 헤더에 쓰는 언어([AppText.language])가 화면 언어와 같고, 언어를 바꾸면 서버에 저장한다. */
class ServerLanguageTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /** 영어로 끝나면 뒤에 도는 다른 테스트가 한국어 글을 못 찾으므로 한국어로 돌려놓는다. */
    @After fun korean() = compose.startInLanguage("ko")

    @Test fun headerLanguageFollowsTheScreenLanguage() {
        compose.startInLanguage("en")
        assertEquals("en", AppText.language())
        assertEquals("Log In", compose.activity.getString(R.string.auth_login_action))
        compose.startInLanguage("ko")
        assertEquals("ko", AppText.language())
        assertEquals("로그인", compose.activity.getString(R.string.auth_login_action))
    }

    /** 언어를 바꾸면 로그인한 계정에 저장한다(PUT /users/me/language, 푸시·알림 글 언어). */
    @Test fun changingTheLanguageSavesItOnTheServer() {
        compose.startInLanguage("ko")
        compose.waitUntil(5_000) { TestNotificationCalls.languages.lastOrNull() == "ko" }
        TestNotificationCalls.languages.clear()
        compose.startInLanguage("en")
        compose.waitUntil(5_000) { TestNotificationCalls.languages.toList() == listOf("en") }
        compose.startInLanguage("ko")
        compose.waitUntil(5_000) { TestNotificationCalls.languages.toList() == listOf("en", "ko") }
    }
}
