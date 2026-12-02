package com.dailyquest.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.R
import com.dailyquest.app.ui.screens.MAP_LABEL_MAX_WIDTH
import com.dailyquest.app.ui.screens.MapRoomLabel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 방 지도 라벨(이름·인원 한 줄) 단독 렌더링 검증. 서버·네트워크 없음. */
class MapRoomLabelTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun showsNameAndMemberCountInOneLabel() {
        val members = context.getString(R.string.members_count_fmt, 2)
        compose.setContent { MapRoomLabel("study room", 2, onClick = {}) }
        compose.onNodeWithText("study room").assertIsDisplayed()
        compose.onNodeWithText(members).assertIsDisplayed()
        // 이름과 인원이 한 컴포넌트에 들어 있다.
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("study room") and hasText(members)).assertExists()
    }

    @Test fun longNameIsEllipsizedWithinMaxWidthAndMemberCountStaysVisible() {
        val members = context.getString(R.string.members_count_fmt, 12)
        compose.setContent { Box(Modifier.width(390.dp)) { MapRoomLabel("아주아주아주아주 긴 방 이름입니다 정말로 매우 길어요", 12, onClick = {}) } }
        compose.onNode(hasTestTag("mapRoomLabel") and hasText(members)).assertExists()
        val label = compose.onNodeWithTag("mapRoomLabel").getBoundsInRoot()
        val memberBounds = compose.onNodeWithTag("mapRoomMembers", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("인원 글자가 라벨 안에 있어야 한다: $memberBounds / $label", memberBounds.right <= label.right && memberBounds.left >= label.left)
        val w = label.width
        assertTrue("라벨 폭 $w 이(가) 상한 $MAP_LABEL_MAX_WIDTH 이하", w <= MAP_LABEL_MAX_WIDTH + 0.5.dp)
    }

    @Test fun clickInvokesCallbackOnce() {
        var clicks = 0
        compose.setContent { MapRoomLabel("a", 1, onClick = { clicks++ }) }
        compose.onNodeWithTag("mapRoomLabel").performClick()
        assertEquals(1, clicks)
    }

    @Test fun twoLabelsStackedDoNotOverlap() {
        compose.setContent {
            Column {
                MapRoomLabel("방 하나", 1, onClick = {}, modifier = Modifier)
                MapRoomLabel("방 둘", 3, onClick = {}, modifier = Modifier)
            }
        }
        val labels = compose.onAllNodesWithTag("mapRoomLabel")
        val a = labels[0].getBoundsInRoot(); val b = labels[1].getBoundsInRoot()
        assertTrue(a.bottom <= b.top)
    }
}
/** 홈 상단: 슬로건 제거, 탭 이름 '비공개', 탭 전환·방 라벨 동작(FakeApi). */
class HomeHeaderUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @After fun resetFakeServer() { TestRoomCalls.reset() }

    private fun openCatalogItem(number: String) = compose.onNode(hasText(number) and hasClickAction()).performClick()
    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun privateHomeHasNoSloganAndUsesPrivateTabName() {
        val appName = compose.activity.getString(R.string.app_name)
        val splashFirstLine = compose.activity.getString(R.string.splash_slogan).lineSequence().first()
        val privateLabel = compose.activity.getString(R.string.scope_private)
        val publicLabel = compose.activity.getString(R.string.scope_public)
        openCatalogItem("01")
        waitText("서버 내 방 1")
        compose.onNodeWithText(appName).assertExists()
        compose.onNodeWithText(splashFirstLine, substring = true).assertDoesNotExist()
        compose.onNodeWithText(privateLabel).assertExists()
        compose.onNodeWithText(publicLabel).assertExists()
        compose.onNodeWithTag("homeBell").assertExists()
        compose.onNodeWithTag("homeCoin").assertExists()
    }

    @Test fun tabsSwitchBetweenPublicAndPrivateAndLabelOpensRoom() {
        val splashFirstLine = compose.activity.getString(R.string.splash_slogan).lineSequence().first()
        val privateLabel = compose.activity.getString(R.string.scope_private)
        val publicLabel = compose.activity.getString(R.string.scope_public)
        val firstRoomMembers = compose.activity.getString(R.string.members_count_fmt, 1)
        openCatalogItem("01")
        waitText("서버 내 방 1")
        compose.onNodeWithText(publicLabel).performClick()
        waitText("서버 공개방 A")
        compose.onNodeWithText(splashFirstLine, substring = true).assertDoesNotExist()
        compose.onNodeWithText(privateLabel).performClick()
        waitText("서버 내 방 1")
        // 라벨의 이름·인원은 서버 값이며 눌러서 입장한다.
        compose.onAllNodesWithTag("mapRoomLabel").onFirst().assert(hasText("서버 내 방 1") and hasText(firstRoomMembers))
        compose.onNode(hasText("서버 내 방 1") and hasText(firstRoomMembers)).performClick()
        waitText("서버 설명 9101")
    }

    @Test fun publicTabUsesNewVillageBackgroundAndStableHouseTagPerRoomId() {
        val newLabel = compose.activity.getString(R.string.home_filter_new)
        openCatalogItem("02")
        waitText("서버 공개방 A")
        compose.onNodeWithTag("publicVillageBg").assertExists()
        compose.onNodeWithTag("publicRoomHouse-9001", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("publicRoomHouse-9002", useUnmergedTree = true).assertExists()

        // 정렬·검색으로 목록 순서/내용이 바뀌어도 roomId 기반 집 태그는 유지된다.
        compose.onNodeWithText(newLabel).performClick()
        waitText("서버 공개방 A")
        compose.onNodeWithTag("publicRoomHouse-9001", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("publicRoomHouse-9002", useUnmergedTree = true).assertExists()
        compose.onNode(hasSetTextAction()).performTextReplacement("A")
        waitText("서버 공개방 A")
        compose.onNodeWithTag("publicRoomHouse-9001", useUnmergedTree = true).assertExists()
    }
}
