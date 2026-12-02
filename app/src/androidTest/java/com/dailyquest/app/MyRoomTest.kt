package com.dailyquest.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.data.settings.AppLocaleManager
import com.dailyquest.app.data.remote.dto.AvailableItemDto
import com.dailyquest.app.data.remote.dto.DecorItemDto
import com.dailyquest.app.data.remote.dto.DecorationsDto
import com.dailyquest.app.data.remote.dto.PlacementDto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * 개인 방 P-2: 마이페이지의 내 방 카드, "방 꾸미기"(내 방 편집 → 내 방 API로 저장), "아바타 꾸미기"(상점).
 * 내 방은 가짜 서버의 [TestDecorCalls.MY_ROOM] 열쇠에 저장된다. 테스트 앱은 3D를 꺼서 방은 빈 상자(태그·설명은 같음)다.
 */
class MyRoomTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val desk = DecorItemDto(142, "오크 서랍 책상", "DESK", "https://example.invalid/desk_oak.png", null, "desk_oak")

    @Before fun seed() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        TestDecorCalls.reset()
        TestDecorCalls.availableItems = listOf(
            AvailableItemDto(TestDecorCalls.defaultRoom, ownerCount = 1),
            AvailableItemDto(desk, ownerCount = 1),
        )
    }

    @After fun resetFakeServer() { TestRoomCalls.reset(); TestDecorCalls.reset() }

    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitFor(m: SemanticsMatcher) = compose.waitUntil(5_000) { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
    private fun tab(label: String) = compose.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun openMy() {
        compose.onNode(hasText("홈 · 우리만 (마을 지도)") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 내 방 1", substring = true).fetchSemanticsNodes().isNotEmpty() }
        tab("마이").performClick()
        waitTag("myScreen")
        waitTag("myRoomSection")
    }

    private fun myRoomHas(n: Int) = waitFor(hasTestTag("roomView") and hasAnyAncestor(hasTestTag("myRoomSection")) and hasContentDescription("방, 가구 ${n}개"))

    @Test fun myPageShowsMyRoomFromMyRoomApi() {
        TestDecorCalls.seed(
            TestDecorCalls.MY_ROOM,
            DecorationsDto(background = TestDecorCalls.defaultRoom, placements = listOf(PlacementDto(1, desk, ownerId = 1, x = 0.2, y = 0.25, z = 0, rotation = 0))),
        )
        openMy()
        myRoomHas(1)
        compose.runOnIdle { assertTrue("내 방 API로 읽는다", TestDecorCalls.MY_ROOM in TestDecorCalls.getRequests) }
    }

    @Test fun decoratingMyRoomSavesToMyRoomAndShowsItOnMyPage() {
        openMy()
        myRoomHas(0)
        compose.onNodeWithTag("myRoomDecorate").performScrollTo().performClick()
        waitFor(hasText("내 방 꾸미기"))
        compose.onNodeWithTag("decorTray_142").performClick()
        waitFor(hasTestTag("decorEditStatus") and hasText("가구 1개"))
        compose.onNodeWithTag("decorSave").performClick()

        // 마이페이지로 돌아와 저장한 가구를 보여 준다
        waitTag("myScreen")
        myRoomHas(1)
        compose.runOnIdle {
            val (key, body) = TestDecorCalls.saveRequests.single()
            assertEquals("내 방으로 저장", TestDecorCalls.MY_ROOM, key)
            assertEquals("한 번도 저장 안 한 내 방은 기본 방을 배경으로", 9001L, body.backgroundItemId)
            assertEquals(142L, body.placements.single().itemId)
        }
    }

    @Test fun avatarDecorateOpensTheShop() {
        openMy()
        compose.onNodeWithTag("myAvatarDecorate").performScrollTo().performClick()
        // 상점 아바타 탭(위에 내 아바타 미리보기가 있는 탭)이 열린다
        waitTag("shopType_AVATAR")
        waitTag("shopAvatarSmall")
    }
}
