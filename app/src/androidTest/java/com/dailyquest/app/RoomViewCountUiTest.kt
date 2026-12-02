package com.dailyquest.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * 조회수 증가(POST /rooms/{id}/view)는 공개방 목록에서 방에 실제로 들어갈 때 한 번만 보낸다.
 * FakeApi로 호출 기록만 확인하며 실서버에는 어떤 요청도 보내지 않는다.
 * 9001: 미참여 공개방(미리보기 팝업), 9002: 참여 중인 공개방(바로 입장), 9101: 내 방.
 */
class RoomViewCountUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun forceKoreanLocale() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    @After fun resetFakeServer() { TestRoomCalls.reset() }

    private fun click(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun views() = TestRoomCalls.viewRecorded.toList()

    private fun openPublicList() {
        click("홈 · 공개 (다른 마을 구경)")
        waitText("서버 공개방 A")
    }

    private fun openPreview() {
        click("서버 공개방 A")
        waitTag("publicJoin")
    }

    @Test fun previewOpenAndCloseSendsNoView() {
        openPublicList()
        openPreview()
        compose.onNodeWithTag("publicClose").performClick()
        compose.onNodeWithTag("publicPreview").assertDoesNotExist()
        openPreview()
        Espresso.pressBack()
        compose.waitForIdle()
        assertEquals(emptyList<Long>(), views())
    }

    @Test fun browseEntersRoomAndSendsOneView() {
        openPublicList()
        openPreview()
        assertEquals("미리보기만으로는 보내지 않는다", emptyList<Long>(), views())
        compose.onNodeWithTag("publicBrowse").performClick()
        waitText("참여하지 않은 공개방이에요")
        assertEquals(listOf(9001L), views())
    }

    @Test fun joinFromPreviewEntersRoomAndSendsOneView() {
        openPublicList()
        openPreview()
        compose.onNodeWithTag("publicJoin").performClick()
        waitText("서버 설명 9001")
        compose.waitForIdle()
        assertEquals(listOf(9001L), views())
    }

    @Test fun joinedCardEntersDirectlyAndFastDoubleClickSendsOneView() {
        openPublicList()
        compose.onNode(hasText("서버 공개방 B") and hasClickAction()).performTouchInput { doubleClick() }
        waitText("서버 설명 9002")
        compose.waitForIdle()
        assertEquals(listOf(9002L), views())
        // 방 안에서 탭을 오가도 추가 호출은 없다.
        click("미션"); compose.waitForIdle()
        click("피드"); compose.waitForIdle()
        assertEquals(listOf(9002L), views())
    }

    @Test fun backToListAndEnteringAgainSendsNewView() {
        openPublicList()
        click("서버 공개방 B")
        waitText("서버 설명 9002")
        Espresso.pressBack()
        waitText("서버 공개방 A")
        click("서버 공개방 B")
        waitText("서버 설명 9002")
        compose.waitForIdle()
        assertEquals(listOf(9002L, 9002L), views())
    }

    @Test fun viewFailureNeverBlocksEntryOrShowsError() {
        for (status in listOf(403 to "FORBIDDEN", 404 to "ROOM_NOT_FOUND")) {
            TestRoomCalls.reset()
            TestRoomCalls.viewFailure = HttpException(
                Response.error<Any>(status.first, """{"code":"${status.second}","message":"x"}""".toResponseBody("application/json".toMediaType()))
            )
            if (compose.onAllNodesWithText("서버 공개방 B").fetchSemanticsNodes().isEmpty()) openPublicList()
            click("서버 공개방 B")
            waitText("서버 설명 9002")
            compose.waitForIdle()
            assertEquals("실패해도 재시도하지 않는다", listOf(9002L), views())
            Espresso.pressBack()
            waitText("서버 공개방 A")
        }
        TestRoomCalls.viewFailure = java.io.IOException("offline")
        click("서버 공개방 B")
        waitText("서버 설명 9002")
        compose.waitForIdle()
        assertEquals(listOf(9002L, 9002L), views().take(2))
    }

    @Test fun myRoomEntryFromHomeMapSendsNoView() {
        click("홈 · 우리만 (마을 지도)")
        waitText("서버 내 방 1")
        compose.onNode(hasText("서버 내 방 1") and hasText("1명")).performClick()
        waitText("서버 설명 9101")
        click("미션"); compose.waitForIdle()
        click("피드"); compose.waitForIdle()
        assertEquals(emptyList<Long>(), views())
    }
}
