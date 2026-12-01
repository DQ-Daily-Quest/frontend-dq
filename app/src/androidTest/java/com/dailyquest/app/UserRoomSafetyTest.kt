package com.dailyquest.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.remote.dto.RoomMemberDto
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.safety.UserSafety
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** 테스트 앱의 신고·차단. [ready]가 false면 앱처럼 "준비 중"(백엔드 API 전). 보낸 요청을 [calls]에 남긴다. */
object TestSafetyCalls : UserSafety {
    @Volatile override var ready: Boolean = true
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    override suspend fun report(userId: Long, reason: ReportReason): ApiResult<Unit> { calls += "report:$userId:${reason.code}"; return ApiResult.Success(Unit) }
    override suspend fun block(userId: Long): ApiResult<Unit> { calls += "block:$userId"; return ApiResult.Success(Unit) }

    fun reset() { ready = true; calls.clear() }
}

/**
 * 사용자 신고·차단 1단계: 다른 사람 방 아래의 "신고하기"·"차단하기".
 * 방 9101의 서버멤버(8)는 인증이 없어 얼굴을 누르면 바로 그 사람 방이 열린다.
 */
class UserRoomSafetyTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { TestRoomCalls.reset(); TestDecorCalls.reset(); TestSafetyCalls.reset() }
    }).around(compose)

    @After fun reset() { TestRoomCalls.reset(); TestDecorCalls.reset(); TestSafetyCalls.reset() }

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

    @Test fun reportNeedsAReasonAndSendsIt() {
        openRoomOf(8)
        compose.onNodeWithTag("userReport").performScrollTo().performClick()
        waitTag("userReportDialog")
        compose.onNodeWithTag("userReportConfirm").assertIsNotEnabled()
        compose.onNodeWithTag("reportReason_SPAM").performClick()
        compose.onNodeWithTag("userReportConfirm").assertIsEnabled().performClick()
        waitGone("userReportDialog")
        waitToast("신고했어요", "성공")
        compose.runOnIdle { assertEquals(listOf("report:8:SPAM"), TestSafetyCalls.calls.toList()) }
        // 신고만 하면 그 사람 방에 그대로 있다
        compose.onNodeWithTag("userRoom").assertExists()
    }

    @Test fun blockAsksFirstThenLeavesTheRoom() {
        openRoomOf(8)
        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        waitTag("userBlockConfirm")
        // 취소하면 아무것도 보내지 않는다
        compose.onNodeWithTag("userBlockCancel").performClick()
        waitGone("userBlockConfirm")
        assertTrue(TestSafetyCalls.calls.isEmpty())

        compose.onNodeWithTag("userBlock").performScrollTo().performClick()
        compose.onNodeWithTag("userBlockConfirm").performClick()
        waitGone("userRoom")
        waitToast("서버멤버님을 차단했어요", "성공")
        compose.runOnIdle { assertEquals(listOf("block:8"), TestSafetyCalls.calls.toList()) }
    }

    @Test fun beforeTheServerApiItOnlySaysComingSoon() {
        TestSafetyCalls.ready = false
        openRoomOf(8)
        compose.onNodeWithTag("userReport").performScrollTo().performClick()
        compose.onNodeWithTag("reportReason_OTHER").performClick()
        compose.onNodeWithTag("userReportConfirm").performClick()
        waitGone("userReportDialog")
        waitToast("준비하고 있어요", "실패")
        compose.runOnIdle { assertTrue("보내지 않는다", TestSafetyCalls.calls.isEmpty()) }
    }

    @Test fun myOwnRoomHasNoReportOrBlock() {
        TestRoomCalls.extraMembers += RoomMemberDto(userId = 1, nickname = "uitest", role = "MEMBER")
        openRoomOf(1)
        compose.onNodeWithTag("userRoomName").assertExists()
        compose.onNodeWithTag("userReport").assertDoesNotExist()
        compose.onNodeWithTag("userBlock").assertDoesNotExist()
    }
}
