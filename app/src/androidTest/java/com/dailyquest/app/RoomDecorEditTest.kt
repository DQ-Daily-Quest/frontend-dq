package com.dailyquest.app

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppLocaleManager
import com.dailyquest.app.data.remote.dto.AvailableItemDto
import com.dailyquest.app.data.remote.dto.DecorItemDto
import com.dailyquest.app.data.remote.dto.DecorationsDto
import com.dailyquest.app.data.remote.dto.PlacementDto
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * STEP 10-6 꾸미기 편집 화면 (앱 전체 + 가짜 서버). 방 9101("서버 내 방 1")에서 "방 꾸미기"로 들어간다.
 * 3D 방 4-4부터 방은 3D(10×8)다. 가구 목록: 책상(멤버 2명 보유), 의자(1명 보유).
 * 3D에서 누르기·끌기 계산은 단위 테스트(Room3dTest)와 디버그 화면에서 확인한다.
 */
class RoomDecorEditTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val desk = DecorItemDto(142, "오크 서랍 책상", "DESK", "https://example.invalid/desk_oak.png", null, "desk_oak")
    private val chair = DecorItemDto(143, "세이지 다이닝 체어", "CHAIR", "https://example.invalid/chair_sage.png", null, "chair_sage")

    @Before fun seed() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        TestDecorCalls.reset()
        TestDecorCalls.availableItems = listOf(
            AvailableItemDto(TestDecorCalls.defaultRoom, ownerCount = 2),
            AvailableItemDto(desk, ownerCount = 2),
            AvailableItemDto(chair, ownerCount = 1),
        )
    }

    @After fun resetFakeServer() { TestRoomCalls.reset(); TestDecorCalls.reset() }

    private fun click(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    private fun status(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("decorEditStatus") and hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }
    // 가구 카드는 통째로 누르는 버튼이라 안의 글자가 하나로 합쳐진다. 합치기 전 구조에서 "남은 N개" 글자를 찾는다.
    private fun remaining(id: Long, text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("decorTrayRemaining_$id") and hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun itemsText(n: Int) = compose.activity.getString(R.string.room_decor_status_items_fmt, n)
    private fun remainingText(n: Int) = compose.activity.getString(R.string.room_decor_remaining_fmt, n)

    private fun openEditor() {
        click("홈 · 우리만 (마을 지도)")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 내 방 1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("서버 내 방 1").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9101").fetchSemanticsNodes().isNotEmpty() }
        waitTag("roomDecorEdit")
        compose.onNodeWithTag("roomDecorEdit").performScrollTo().performClick()
        waitTag("decorEditRoom")
    }

    @Test fun emptyRoomShowsTrayWithRemainingCounts() {
        openEditor()
        status(itemsText(0))
        compose.onNodeWithTag("decorTray_142").assertExists()
        compose.onNodeWithTag("decorTray_143").assertExists()
        compose.onNodeWithTag("decorTray_9001").assertDoesNotExist() // 기본 방(바닥)은 가구 목록에 없다
        remaining(142, remainingText(2))
        remaining(143, remainingText(1))
    }

    @Test fun addRotateRemoveUpdatesRoomAndCounts() {
        openEditor()
        compose.onNodeWithTag("decorTray_142").performClick()
        status(itemsText(1))
        compose.onNode(hasTestTag("decorEditSelected") and hasText("오크 서랍 책상")).assertExists()
        compose.onNode(hasTestTag("roomView") and hasAnyAncestor(hasTestTag("decorEditRoom")) and hasContentDescription("방, 가구 1개")).assertExists()
        remaining(142, remainingText(1))

        compose.onNodeWithTag("decorRotateRight").performClick()
        status(itemsText(1)) // 돌려도 겹치거나 방 밖으로 나가지 않는다
        compose.onNodeWithTag("decorRotateLeft").performClick()
        status(itemsText(1))

        compose.onNodeWithTag("decorTray_142").performClick()
        status(itemsText(2))
        remaining(142, remainingText(0))

        compose.onNodeWithTag("decorRemove").performClick()
        status(itemsText(1))
        remaining(142, remainingText(1))
        compose.onNodeWithTag("decorEditSelected").assertDoesNotExist()
    }

    @Test fun cannotPlaceMoreThanMembersOwn() {
        openEditor()
        compose.onNodeWithTag("decorTray_143").performClick()
        status(itemsText(1))
        remaining(143, remainingText(0))
        compose.onNodeWithTag("decorTray_143").performClick()
        status(itemsText(1)) // 그대로 (이유는 토스트로 알려 준다)
    }

    @Test fun savedFurnitureIsLoadedIntoEditor() {
        TestDecorCalls.seed(
            9101,
            DecorationsDto(
                roomId = 9101,
                background = TestDecorCalls.defaultRoom,
                placements = listOf(PlacementDto(1, desk, ownerId = 1, x = 0.25, y = 0.25, z = 1, rotation = 0)),
            ),
        )
        openEditor()
        status(itemsText(1))
        remaining(142, remainingText(1))
    }

    @Test fun loadFailureShowsRetry() {
        openEditorWithFailure()
        TestDecorCalls.failure = null
        compose.onNodeWithTag("decorEditRetry").performClick()
        status(itemsText(0))
    }

    private fun openEditorWithFailure() {
        click("홈 · 우리만 (마을 지도)")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 내 방 1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("서버 내 방 1").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9101").fetchSemanticsNodes().isNotEmpty() }
        waitTag("roomDecorEdit")
        TestDecorCalls.failure = IOException("offline")
        compose.onNodeWithTag("roomDecorEdit").performScrollTo().performClick()
        waitTag("decorEditError")
        waitTag("decorEditRetry")
    }

    @Test fun backReturnsToRoom() {
        openEditor()
        Espresso.pressBack()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9101").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("decorEdit").assertDoesNotExist()
    }
}
