package com.dailyquest.app

import org.junit.Before
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.dailyquest.app.data.remote.dto.RoomOwnerDto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/**
 * 사용자 신고·차단 S-3 (api.md 13장): 인증 상세·피드의 인증 신고와 올린 사람 차단, 방 ⋮ 메뉴의 방 신고. 가짜 서버([TestSafetyCalls]).
 * 방 9101은 내가 방장, 9103은 멤버. 인증 7301은 서버방장(7)이, 7302는 내가(1) 올렸다.
 */
class ProofRoomSafetyTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            TestRoomCalls.reset(); TestProofCalls.reset(); TestSafetyCalls.reset(); TestMissionCalls.seeded = true
            TestProofCalls.seedPending(7301, 9101, 8001, status = "APPROVED")
            TestProofCalls.seedPending(7302, 9101, 8001, user = RoomOwnerDto(1, "uitest"), status = "APPROVED")
        }
    }).around(compose)

    @Before fun korean() = compose.startInLanguage("ko")

    @After fun reset() { TestRoomCalls.reset(); TestMissionCalls.reset(); TestProofCalls.reset(); TestSafetyCalls.reset() }

    private fun click(text: String) = compose.onNode(hasText(text) and hasClickAction()).performClick()
    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
    private fun waitToast(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("dqToast") and hasText(text, substring = true) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "성공"))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun openRoom(n: Int) {
        click("홈 · 우리만 (마을 지도)"); waitText("서버 내 방 1")
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("서버 내 방 $n", substring = true)).performClick()
        waitText("서버 설명 ${9100 + n}")
    }

    private fun openFeed() {
        openRoom(1)
        click("미션")
        waitText("서버 앱 미션 9101")
        compose.onNodeWithTag("roomFeed").performScrollTo().performClick()
        waitTag("feedItem-7301")
    }

    private fun reportWith(reason: String) {
        waitTag("reportDialog")
        compose.onNodeWithTag("reportReason_$reason").performClick()
        compose.onNodeWithTag("reportConfirm").performClick()
        waitGone("reportDialog")
    }

    @Test fun proofDetailReportsTheProofAndGoesBack() {
        openFeed()
        compose.onNodeWithTag("feedItem-7301").performClick()
        waitTag("proofReport")
        compose.onNodeWithTag("proofReport").performScrollTo().performClick()
        compose.onNodeWithText("이 인증을 신고할까요?").assertExists()
        reportWith("SEXUAL")
        waitToast("신고가 접수됐어요")
        // 신고한 인증은 내 목록에서 빠지므로 이전 화면(피드)으로 돌아간다
        waitGone("proofDetail")
        compose.runOnIdle {
            val r = TestSafetyCalls.reports.single()
            assertEquals(listOf("PROOF", "7301", "SEXUAL"), listOf(r.targetType, r.targetId.toString(), r.reason))
        }
    }

    @Test fun proofDetailBlocksTheAuthor() {
        openFeed()
        compose.onNodeWithTag("feedItem-7301").performClick()
        waitTag("proofBlockAuthor")
        compose.onNodeWithTag("proofBlockAuthor").performScrollTo().performClick()
        compose.onNodeWithText("서버방장님을 차단할까요?").assertExists()
        compose.onNodeWithTag("blockConfirm").performClick()
        waitToast("서버방장님을 차단했어요")
        waitGone("proofDetail")
        compose.runOnIdle { assertEquals(listOf("block:7"), TestSafetyCalls.calls.toList()) }
    }

    @Test fun myProofHasNoReportOrBlock() {
        openFeed()
        compose.onNodeWithTag("feedItem-7302").performClick()
        waitTag("reactionBar")
        compose.onNodeWithTag("proofReport").assertDoesNotExist()
        compose.onNodeWithTag("proofBlockAuthor").assertDoesNotExist()
    }

    @Test fun feedCardMenuReportsAndBlocks() {
        openFeed()
        // 내 인증 카드에는 ⋮이 없다
        compose.onNodeWithTag("feedMenu-7302").assertDoesNotExist()

        compose.onNodeWithTag("feedMenu-7301").performClick()
        compose.onNodeWithTag("feedReport-7301").performClick()
        reportWith("SPAM")
        waitToast("신고가 접수됐어요")
        // 피드는 그대로(목록을 다시 받는다)
        compose.onNodeWithTag("feed").assertExists()

        compose.onNodeWithTag("feedMenu-7301").performClick()
        compose.onNodeWithText("서버방장님 차단하기").assertExists()
        compose.onNodeWithTag("feedBlock-7301").performClick()
        compose.onNodeWithTag("blockConfirm").performClick()
        waitToast("서버방장님을 차단했어요")
        compose.runOnIdle {
            assertEquals(listOf("PROOF:7301:SPAM"), TestSafetyCalls.reports.map { "${it.targetType}:${it.targetId}:${it.reason}" })
            assertEquals(listOf("block:7"), TestSafetyCalls.calls.toList())
            assertTrue("목록을 다시 받았다", TestProofCalls.calls.count { it == "feed:9101" } >= 2)
        }
    }

    @Test fun roomMenuReportsTheRoomOnlyForMembers() {
        // 방장인 방(9101)에는 "방 신고하기"가 없다
        openRoom(1)
        compose.onNodeWithTag("roomMenu").performClick()
        waitTag("menuLeave")
        compose.onNodeWithTag("menuReport").assertDoesNotExist()
    }

    @Test fun roomMenuReportsTheRoom() {
        openRoom(3)
        compose.onNodeWithTag("roomMenu").performClick()
        compose.onNodeWithTag("menuReport").performClick()
        compose.onNodeWithText("이 방을 신고할까요?").assertExists()
        reportWith("HATE")
        waitToast("신고가 접수됐어요")
        compose.runOnIdle {
            assertEquals(listOf("ROOM:9103:HATE"), TestSafetyCalls.reports.map { "${it.targetType}:${it.targetId}:${it.reason}" })
        }
    }
}
