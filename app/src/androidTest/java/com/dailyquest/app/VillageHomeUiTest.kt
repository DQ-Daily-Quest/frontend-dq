package com.dailyquest.app

import android.graphics.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.annotation.StringRes
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** 마을 지도의 집(`villageHouse-<roomId>`) 전부. */
internal fun villageHouses() = SemanticsMatcher("villageHouse-*") {
    it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("villageHouse-") == true
}

/**
 * 동적 마을 지도: 방 개수만큼 집이 생기고, 많아도 스크롤로 모두 접근할 수 있다 (FakeApi, 실서버 요청 없음).
 * 내 방은 9101부터 "서버 내 방 N"이며 개수는 [TestRoomCalls.mineCount]로 정한다.
 */
class VillageHomeUiTest {
    private val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(@StringRes id: Int, vararg args: Any) = ctx.getString(id, *args)

    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { TestRoomCalls.reset() }
    }).around(compose)

    @After fun resetFakeServer() {
        scenario?.close()
        TestRoomCalls.reset()
    }

    /** 내 방이 [rooms]개인 서버 상태로 앱을 새로 띄워 홈(비공개)을 연다. 방 목록은 활동을 만들 때 받아 오므로 그 전에 개수를 정한다. */
    private fun openHome(rooms: Int) {
        scenario?.close()
        AppLocaleManager.setLocale(ctx, "ko")
        TestRoomCalls.mineCount = rooms
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("01") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("01") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("myRoomsCount").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("myRoomsCount").assertTextContains(text(R.string.home_my_rooms_count_fmt, rooms))
        compose.waitForIdle()
    }

    private fun houseCount() = compose.onAllNodes(villageHouses()).fetchSemanticsNodes().size
    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.let {
        Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
    }
    /** 라벨 안(화면 폭 안)에 "N명"이 잘리지 않고 들어 있는지. 라벨은 눌리는 한 덩어리라 합치기 전 트리의 위치로 확인한다. */
    private fun assertMembersShownInside(label: SemanticsMatcher) {
        val l = compose.onNode(label).fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val inside = compose.onAllNodes(hasTestTag("mapRoomMembers"), useUnmergedTree = true).fetchSemanticsNodes().filter {
            val b = it.boundsInRoot
            b.width > 0f && b.left >= l.left - 1f && b.right <= l.right + 1f && b.top >= l.top - 1f && b.bottom <= l.bottom + 1f && b.right <= root.right
        }
        assertTrue("라벨 안에 인원이 보여야 해요", inside.isNotEmpty())
    }

    private fun swipeVillage() { compose.onNodeWithTag("villageScroll").performTouchInput { swipeUp() }; compose.waitForIdle() }

    /** 방 라벨이 바텀시트에 가리지 않고 마을 영역 안에 보일 때까지 마을을 올린다. */
    private fun scrollVillageTo(roomId: Long) {
        val area = bounds("villageScroll")
        repeat(12) {
            val nodes = compose.onAllNodes(hasTestTag("villageHouse-$roomId"), useUnmergedTree = true).fetchSemanticsNodes()
            if (nodes.isNotEmpty() && nodes.first().boundsInRoot.bottom <= area.bottom - 40f && nodes.first().boundsInRoot.top >= area.top) return
            swipeVillage()
        }
        throw AssertionError("집 $roomId 을(를) 스크롤해도 볼 수 없어요.")
    }

    @Test fun noRoomsShowsAnEmptyVillageWithoutHouses() {
        openHome(0)
        assertEquals(0, houseCount())
        compose.onNodeWithTag("villageBackground").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.home_empty_rooms)).assertExists()
    }

    @Test fun oneAndTwoRoomsGetOneAndTwoHouses() {
        openHome(1)
        assertEquals(1, houseCount())
        compose.onNodeWithTag("villageHouse-9101").assertIsDisplayed()
        openHome(2)
        assertEquals(2, houseCount())
    }

    @Test fun fourRoomsFillTheBaseVillageWithoutScrolling() {
        openHome(4)
        compose.onAllNodes(villageHouses()).assertCountEquals(4)
        val ids = (9101L..9104L)
        val houses = ids.associateWith { bounds("villageHouse-$it") }
        val area = bounds("villageScroll")
        ids.forEach { id ->
            val h = houses.getValue(id)
            assertTrue("집 $id 가 마을 영역 안에 있어야 해요", h.top >= area.top && h.bottom <= area.bottom)
            // 이름·인원은 해당 집 가까이(가운데 정렬), 얼굴은 같은 집 앞에만 있다.
            val faces = bounds("mapRoomFaces-$id")
            assertTrue("얼굴이 집 $id 가운데 근처여야 해요", Math.abs(faces.exactCenterX() - h.exactCenterX()) <= 24f * 3)
            assertTrue("얼굴은 집 아랫부분에 놓여요", faces.top >= h.top + h.height() / 2)
        }
        // 서로 다른 집이 겹치지 않는다.
        val list = houses.values.toList()
        for (i in list.indices) for (j in i + 1 until list.size) {
            assertTrue("집이 겹침 $i/$j", !Rect.intersects(list[i], list[j]))
        }
        // 방 이름·인원은 서버 값 그대로.
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("서버 내 방 3", substring = true)).assertIsDisplayed()
        assertMembersShownInside(hasTestTag("mapRoomLabel") and hasText("서버 내 방 3", substring = true))
    }

    @Test fun fiveRoomsAddAFifthHouseReachableByScrolling() {
        openHome(5)
        compose.waitUntil(5_000) { houseCount() >= 5 }
        compose.onAllNodes(villageHouses()).assertCountEquals(5)
        compose.onNodeWithText(text(R.string.home_prev)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.home_next)).assertDoesNotExist()
        compose.onNodeWithTag("myRoomsPageInfo").assertDoesNotExist()
        scrollVillageTo(9105)
        compose.onNodeWithText("서버 내 방 5").assertIsDisplayed()
    }

    @Test fun nineRoomsEnablePagingAndKeepEightPerPage() {
        openHome(9)
        compose.onNodeWithTag("myRoomsPageInfo").assertTextContains(text(R.string.home_page_info_fmt, 1, 2))
        compose.onNodeWithText(text(R.string.home_prev)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.home_next)).assertIsEnabled()
        compose.onAllNodes(villageHouses()).assertCountEquals(8)
        compose.onNodeWithTag("villageHouse-9109").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.home_next)).performClick()
        compose.onNodeWithTag("myRoomsPageInfo").assertTextContains(text(R.string.home_page_info_fmt, 2, 2))
        compose.onNodeWithText(text(R.string.home_prev)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.home_next)).assertIsNotEnabled()
        compose.onAllNodes(villageHouses()).assertCountEquals(1)
        compose.onNodeWithTag("villageHouse-9109", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun pageChangeResetsVillageScrollToTop() {
        openHome(9)
        val firstPageTop = bounds("villageHouse-9101").top
        // 페이지 내부에서 아래로 내린 뒤 페이지를 바꾸면 스크롤이 0으로 초기화되어야 한다.
        swipeVillage(); swipeVillage()
        compose.onNodeWithText(text(R.string.home_next)).performClick()
        val secondPageTop = bounds("villageHouse-9109").top
        assertTrue("페이지 전환 후 스크롤은 맨 위여야 해요", kotlin.math.abs(secondPageTop - firstPageTop) <= 6)
        compose.onNodeWithText(text(R.string.home_prev)).performClick()
        assertTrue("이전 페이지로 돌아와도 맨 위여야 해요", kotlin.math.abs(bounds("villageHouse-9101").top - firstPageTop) <= 6)
    }

    @Test fun twelveRoomsNeedPageNavigationAndEveryRoomHasExactlyOneHouse() {
        openHome(12)
        // 멤버 조회는 화면 근처 집만 한다(모든 방에 한꺼번에 요청하지 않는다).
        compose.waitForIdle()
        assertTrue("한 번에 12개 방 멤버를 모두 받으면 안 돼요: ${TestRoomCalls.membersRequested.size}", TestRoomCalls.membersRequested.size < 12)
        val seen = linkedSetOf<Long>()
        repeat(8) {
            compose.onAllNodes(villageHouses()).fetchSemanticsNodes().forEach { n ->
                seen += n.config[SemanticsProperties.TestTag].removePrefix("villageHouse-").toLong()
            }
            swipeVillage()
        }
        compose.onNodeWithText(text(R.string.home_next)).performClick()
        compose.onNodeWithTag("myRoomsPageInfo").assertTextContains(text(R.string.home_page_info_fmt, 2, 2))
        repeat(8) {
            compose.onAllNodes(villageHouses()).fetchSemanticsNodes().forEach { n ->
                seen += n.config[SemanticsProperties.TestTag].removePrefix("villageHouse-").toLong()
            }
            swipeVillage()
        }
        assertEquals((9101L..9112L).toSet(), seen)
        assertTrue("스크롤로 지나간 방 멤버만 받는다", TestRoomCalls.membersRequested.toSet().size <= 12)
    }

    @Test fun clickingAHouseOpensItsOwnRoomWithoutRecordingAView() {
        openHome(5)
        compose.onNodeWithTag("villageHouse-9102", useUnmergedTree = true).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9102").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("내 방 입장은 조회수 POST를 보내지 않는다", TestRoomCalls.viewRecorded.isEmpty())
    }

    @Test fun clickingTheNameLabelOpensItsOwnRoom() {
        openHome(5)
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("서버 내 방 3", substring = true)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9103").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun lastRoomOfManyOpensItsRoomAfterScrolling() {
        openHome(9)
        compose.onNodeWithText(text(R.string.home_next)).performClick()
        scrollVillageTo(9109)
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("서버 내 방 9", substring = true)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 설명 9109").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(TestRoomCalls.viewRecorded.isEmpty())
    }

    @Test fun longRoomNameStaysInsideItsLabelAndKeepsTheMemberCount() {
        val long = "아주아주아주 긴 방 이름이라서 한 줄에 다 들어가지 않아요"
        TestRoomCalls.renamed[9101] = long
        openHome(5)
        val label = compose.onNode(hasTestTag("mapRoomLabel") and hasText(long, substring = true))
        label.assertIsDisplayed()
        val b = label.fetchSemanticsNode().boundsInRoot
        val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // 라벨은 화면 폭 안에 있고, 방 이름이 길어도 라벨 폭은 상한(136dp x 화면 배율)을 넘지 않는다.
        assertTrue("라벨이 화면을 벗어남", b.left >= 0f && b.right <= root.right)
        val scale = root.width / (390f * density)
        assertTrue("라벨 폭 ${b.width} 상한 초과", b.width <= 136f * density * scale + 2f)
        assertMembersShownInside(hasTestTag("mapRoomLabel") and hasText(long, substring = true))
    }

    @Test fun scrollingTheVillageDoesNotMoveTheBottomSheetAndViceVersa() {
        openHome(12)
        val sheetBefore = bounds("myRoomsCount")
        val houseBefore = bounds("villageHouse-9101")
        swipeVillage()
        assertEquals("마을을 스크롤해도 바텀시트는 그대로", sheetBefore, bounds("myRoomsCount"))
        compose.onNodeWithTag("villageScroll").performTouchInput { swipeUp(startY = bottom, endY = top) }
        compose.waitForIdle()
        val houseMid = compose.onAllNodes(hasTestTag("villageHouse-9101"), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("마을이 위로 올라갔어야 해요", houseMid.isEmpty() || houseMid.first().boundsInRoot.top < houseBefore.top)
        // 바텀시트 위에서 스크롤해도 마을은 움직이지 않는다.
        compose.onNodeWithText(text(R.string.home_create_room)).performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals("바텀시트 스크롤이 마을을 움직이면 안 돼요", sheetBefore.left, bounds("myRoomsCount").left)
    }

    @Test fun switchingToPublicAndBackKeepsAllHouses() {
        openHome(5)
        compose.onNodeWithTag("scopePublic").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 공개방 A").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("scopePrivate").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.home_my_rooms_count_fmt, 5)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(5_000) { houseCount() >= 5 }
        assertEquals(5, houseCount())
        assertTrue(compose.onAllNodesWithTag("villageScroll").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun pageUiDisappearsAndPageResetsWhenRoomCountDropsToEight() {
        openHome(9)
        compose.onNodeWithText(text(R.string.home_next)).performClick()
        compose.onNodeWithTag("myRoomsPageInfo").assertTextContains(text(R.string.home_page_info_fmt, 2, 2))
        openHome(8)
        compose.onNodeWithText(text(R.string.home_prev)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.home_next)).assertDoesNotExist()
        compose.onNodeWithTag("myRoomsPageInfo").assertDoesNotExist()
        compose.onNodeWithTag("villageHouse-9101", useUnmergedTree = true).assertIsDisplayed()
    }
}
