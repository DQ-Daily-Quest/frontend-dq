package com.dailyquest.app

import androidx.compose.ui.semantics.Role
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
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.data.remote.dto.BlockedUserDto
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.IOException

/** 사용자 신고·차단 S-4: 마이 → "차단 관리"(목록·차단 풀기). 가짜 서버([TestSafetyCalls]). */
class BlockedUsersTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { TestSafetyCalls.reset() }
    }).around(compose)

    /** 화면 글자를 한국어로 찾으므로 휴대폰 언어와 관계없이 한국어로 시작한다. */
    @Before fun koreanLocale() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    @After fun reset() = TestSafetyCalls.reset()

    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
    private fun waitToast(text: String, state: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasTestTag("dqToast") and hasText(text, substring = true) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun openBlocks() {
        compose.onNode(hasText("홈 · 우리만 (마을 지도)") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("서버 내 방 1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("마이") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
        waitTag("myBlocks")
        compose.onNodeWithTag("myBlocks").performScrollTo().performClick()
        waitTag("blockedUsers")
    }

    @Test fun emptyListSaysNoOneIsBlocked() {
        openBlocks()
        waitTag("blockedUsersEmpty")
        compose.onNodeWithText("차단한 사람이 없어요.").assertExists()
    }

    @Test fun listsBlockedUsersAndUnblocks() {
        TestSafetyCalls.blocked += BlockedUserDto(7, "서버방장", null, "2026-12-02T01:00:00Z")
        TestSafetyCalls.blocked += BlockedUserDto(8, "서버멤버", null, "2026-12-01T01:00:00Z")
        openBlocks()
        waitTag("blocked-7")
        compose.onNodeWithTag("blocked-8").assertExists()
        compose.onNodeWithText("12월 2일 (수) 차단").assertExists()

        compose.onNodeWithTag("unblock-7").performClick()
        waitGone("blocked-7")
        waitToast("서버방장님 차단을 풀었어요", "성공")
        compose.onNodeWithTag("blocked-8").assertExists()
        compose.runOnIdle {
            assertEquals(listOf("unblock:7"), TestSafetyCalls.calls.toList())
            assertEquals(listOf(8L), TestSafetyCalls.blocked.map { it.userId })
        }
    }

    @Test fun blockingInARoomShowsUpHere() {
        // 다른 화면에서 차단하면 들어올 때 새로 받는다
        openBlocks()
        waitTag("blockedUsersEmpty")
        TestSafetyCalls.blocked += BlockedUserDto(8, "서버멤버", null, "2026-12-02T01:00:00Z")
        androidx.test.espresso.Espresso.pressBack()
        waitTag("myBlocks")
        compose.onNodeWithTag("myBlocks").performScrollTo().performClick()
        waitTag("blocked-8")
    }

    @Test fun unblockFailureKeepsTheRow() {
        TestSafetyCalls.blocked += BlockedUserDto(7, "서버방장", null, "2026-12-02T01:00:00Z")
        TestSafetyCalls.unblockFailure = IOException("offline")
        openBlocks()
        waitTag("blocked-7")
        compose.onNodeWithTag("unblock-7").performClick()
        waitToast("네트워크", "실패")
        compose.onNodeWithTag("blocked-7").assertExists()
    }
}
