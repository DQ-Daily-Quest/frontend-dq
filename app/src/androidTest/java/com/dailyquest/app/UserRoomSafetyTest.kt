package com.dailyquest.app

import org.junit.Before
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.dailyquest.app.data.remote.dto.RoomMemberDto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.IOException

/**
 * 사용자 신고·차단 (api.md 13장): 다른 사람 방 아래의 "신고하기"·"차단하기". 가짜 서버([TestSafetyCalls])로 보낸다.
 * 방 9101의 서버멤버(8)는 인증이 없어 얼굴을 누르면 바로 그 사람 방이 열린다.
 */
class UserRoomSafetyTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { TestRoomCalls.reset(); TestDecorCalls.reset(); TestSafetyCalls.reset() }
    }).around(compose)

    @Before fun korean() = compose.startInLanguage("ko")

    /** 영어 테스트가 앱 언어를 영어로 남기면 뒤에 도는 다른 테스트가 한국어 글을 못 찾는다. 끝나면 한국어로 돌려놓는다. */
    @After fun reset() { TestRoomCalls.reset(); TestDecorCalls.reset(); TestSafetyCalls.reset(); compose.startInLanguage("ko") }

    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
    private fun waitToast(text: String, state: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("dqToast") and hasText(text, substring = true) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun openRoomOf(userId: Long) {
        compose.onNode(hasText("홈 · 우리만 (마을 지도)") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 내 방 1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasTestTag("mapRoomLabel") and hasText("서버 내 방 1", substring = true)).performClick()
        waitTag("memberFace-$userId")
        compose.onNodeWithTag("memberFace-$userId").performClick()
        waitTag("userRoom")
    }

    @Test fun reportNeedsAReasonAndSendsItWithTheDetail() {
        openRoomOf(8)
        compose.onNodeWithTag("userReport").performScrollTo().performClick()
        waitTag("reportDialog")
        compose.onNodeWithText("서버멤버님을 신고할까요?").assertExists()
        compose.onNodeWithTag("reportConfirm").assertIsNotEnabled()
        compose.onNodeWithTag("reportReason_HARASSMENT").performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("reportDetail"))).performTextInput("계속 괴롭혀요")
        compose.onNodeWithTag("reportConfirm").assertIsEnabled().performClick()
        waitGone("reportDialog")
        waitToast("신고가 접수됐어요", "성공")
        compose.runOnIdle {
            val r = TestSafetyCalls.reports.single()
            assertEquals(listOf("USER", "8", "HARASSMENT", "계속 괴롭혀요"), listOf(r.targetType, r.targetId.toString(), r.reason, r.detail))
        }
        // 신고만 하면 그 사람 방에 그대로 있다
        compose.onNodeWithTag("userRoom").assertExists()
    }

    @Test fun inEnglishReportAndBlockAreInEnglish() {
        compose.startInLanguage("en")
        openRoomOf(8)
        compose.onNodeWithTag("userReport").performScrollTo().performClick()
        waitTag("reportDialog")
        // 사유 8개
        listOf("Spam or ads", "Sexual content", "Violence", "Harassment", "Hate", "Illegal", "Privacy", "Other").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithTag("reportReason_SPAM").performClick()
        compose.onNodeWithTag("reportConfirm").performClick()
        waitToastText("Your report was received.")
        // 실패 안내(내 것 신고)
        TestSafetyCalls.reportFailure = TestShopCalls.http(409, "CANNOT_REPORT_SELF")
        compose.onNodeWithTag("userReport").performScrollTo().performClick()
        compose.onNodeWithTag("reportReason_SPAM").performClick()
        compose.onNodeWithTag("reportConfirm").performClick()
        waitToastText("You can't report your own content.")
        compose.onNodeWithTag("reportCancel").performClick()
        // 공통 네트워크 오류
        TestSafetyCalls.blockFailure = IOException("offline")
        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        compose.onNodeWithTag("blockConfirm").performClick()
        waitToastText("Can't connect to the network. Check your connection and try again.")
        TestSafetyCalls.blockFailure = null
        compose.onNodeWithTag("blockConfirm").performClick()
        waitToastText("You blocked 서버멤버.")
    }

    private fun waitToastText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("dqToast") and hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun blockAsksFirstThenLeavesTheRoom() {
        openRoomOf(8)
        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        waitTag("blockConfirm")
        // 차단하면 무엇이 바뀌는지 알려 준다
        compose.onNodeWithText("서버멤버님의 인증이 내 피드와 승인 대기에 보이지 않고", substring = true).assertExists()
        // 취소하면 아무것도 보내지 않는다
        compose.onNodeWithTag("blockCancel").performClick()
        waitGone("blockConfirm")
        assertTrue(TestSafetyCalls.calls.isEmpty())

        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        compose.onNodeWithTag("blockConfirm").performClick()
        waitGone("userRoom")
        waitToast("서버멤버님을 차단했어요", "성공")
        compose.runOnIdle {
            assertEquals(listOf("block:8"), TestSafetyCalls.calls.toList())
            assertEquals(listOf(8L), TestSafetyCalls.blocked.map { it.userId })
        }
    }

    @Test fun blockFailureKeepsTheDialogAndShowsWhy() {
        TestSafetyCalls.blockFailure = IOException("offline")
        openRoomOf(8)
        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        compose.onNodeWithTag("blockConfirm").performClick()
        waitToast("네트워크", "실패")
        compose.onNodeWithTag("blockConfirm").assertExists()
        compose.onNodeWithTag("userRoom").assertExists()
    }

    @Test fun myOwnRoomHasNoReportOrBlock() {
        TestRoomCalls.extraMembers += RoomMemberDto(userId = 1, nickname = "uitest", role = "MEMBER")
        openRoomOf(1)
        compose.onNodeWithTag("userRoomName").assertExists()
        compose.onNodeWithTag("userReport").assertDoesNotExist()
        compose.onNodeWithTag("userBlock").assertDoesNotExist()
    }
}
