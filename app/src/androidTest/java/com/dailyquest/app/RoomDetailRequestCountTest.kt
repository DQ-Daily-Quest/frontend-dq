package com.dailyquest.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * 서버는 GET /rooms/{id}를 호출할 때마다 조회수를 1 올린다(API v0.15).
 * 방에 한 번 들어가 탭을 오가는 동안 FakeApi의 방 상세 호출이 1회에 머무는지 검증한다. 실서버에는 요청하지 않는다.
 */
class RoomDetailRequestCountTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @After fun resetFakeServer() { TestRoomCalls.reset() }

    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun tab(label: String) = compose.onNode(hasText(label) and hasClickAction())

    @Test fun enteringRoomAndSwitchingTabsRequestsDetailOnce() {
        TestRoomCalls.reset()
        compose.onNode(hasText("홈 · 우리만 (마을 지도)") and hasClickAction()).performClick()
        waitText("서버 내 방 1")
        compose.onNode(hasText("서버 내 방 1") and hasText("1명")).performClick()
        waitText("서버 설명 9101")
        assertEquals(listOf(9101L), TestRoomCalls.detailRequested.toList())

        tab("미션").performClick(); compose.waitForIdle()
        tab("피드").performClick(); compose.waitForIdle()
        tab("미션").performClick(); compose.waitForIdle()

        assertEquals(listOf(9101L), TestRoomCalls.detailRequested.toList())
        compose.onNodeWithText("랭킹").assertDoesNotExist()
    }
}

