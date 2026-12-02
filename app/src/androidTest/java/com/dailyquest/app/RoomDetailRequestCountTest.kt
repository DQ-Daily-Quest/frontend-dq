package com.dailyquest.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * 방에 한 번 들어가 탭을 오가는 동안 방 상세 호출이 불필요하게 늘지 않는지 검증한다(FakeApi, 실서버 요청 없음).
 * GET 상세는 조회수를 올리지 않지만 불필요한 중복 호출 자체를 막는 회귀 테스트로 유지한다.
 */
class RoomDetailRequestCountTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun forceKoreanLocale() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    @After fun resetFakeServer() { TestRoomCalls.reset() }

    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun tab(tag: String) = compose.onNodeWithTag(tag)

    @Test fun enteringRoomAndSwitchingTabsRequestsDetailOnce() {
        TestRoomCalls.reset()
        compose.onNode(hasText("홈 · 우리만 (마을 지도)") and hasClickAction()).performClick()
        waitText("서버 내 방 1")
        compose.onNode(hasText("서버 내 방 1") and hasText("1명")).performClick()
        waitText("서버 설명 9101")
        assertEquals(listOf(9101L), TestRoomCalls.detailRequested.toList())

        tab("roomTab-Mission").performClick(); compose.waitForIdle()
        tab("roomTab-Feed").performClick(); compose.waitForIdle()
        tab("roomTab-Mission").performClick(); compose.waitForIdle()

        assertEquals(listOf(9101L), TestRoomCalls.detailRequested.toList())
        compose.onNodeWithText("랭킹").assertDoesNotExist()
    }
}
