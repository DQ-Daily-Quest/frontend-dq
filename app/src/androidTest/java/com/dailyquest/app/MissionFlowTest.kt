package com.dailyquest.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.MissionTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

/** FakeApi 기반 STEP 4 미션 흐름. 실제 서버에는 요청을 보내지 않는다. */
class MissionFlowTest {
    private companion object {
        const val ROOM_ID = 9101L
        const val APP_MISSION_9101 = 8001L
        const val APP_MISSION_9102 = 8003L
        const val KST_ZONE = "Asia/Seoul"
    }

    private val compose = createAndroidComposeRule<MainActivity>()
    // 앱 시작 시 전역 미션 목록이 로드되므로 시드는 Activity 시작 전에 설정한다.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { TestRoomCalls.reset(); TestMissionCalls.seeded = true }
    }).around(compose)

    /** 영어 테스트가 앱 언어를 영어로 남기면 뒤에 도는 다른 테스트가 한국어 글을 못 찾는다. 끝나면 한국어로 돌려놓는다. */
    @After fun resetFakeServer() { TestRoomCalls.reset(); compose.startInLanguage("ko") }

    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitMission(id: Long) = waitTag("mission-$id")
    private val contentField = hasSetTextAction() and !hasTestTag("rewardValue")

    private fun fixedSampleDateLabel(): String {
        val locale = compose.activity.resources.configuration.locales.get(0)
        val pattern = compose.activity.getString(R.string.mission_kst_date_pattern)
        val ms = MissionTime.parse("2025-04-17T00:00:00Z")!!
        return SimpleDateFormat(pattern, locale).apply { timeZone = TimeZone.getTimeZone(KST_ZONE) }.format(Date(ms))
    }

    private fun openHome() {
        compose.onNode(hasText("01") and hasClickAction()).performClick()
        waitTag("scopePrivate")
        compose.onNodeWithTag("scopePrivate").performClick()
        waitTag("villageHouse-$ROOM_ID")
    }

    private fun openRoomMissions() {
        openHome()
        compose.onNodeWithTag("villageHouse-$ROOM_ID", useUnmergedTree = true).performClick()
        waitTag("roomDetail")
        compose.onNodeWithTag("roomTab-Mission").performClick()
        waitTag("roomMissions")
        waitMission(APP_MISSION_9101)
    }

    @Test fun homeShowsServerMissionsWithRoomNamesAndNoMockOrFixedDate() {
        openHome()
        waitTag("homeMissions")
        waitMission(APP_MISSION_9101)
        compose.onNodeWithTag("mission-$APP_MISSION_9101").assertExists()
        assert(compose.onAllNodesWithText("서버 내 방 2", substring = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("mission-$APP_MISSION_9102").assertExists()
        compose.onNodeWithText(fixedSampleDateLabel(), substring = true).assertDoesNotExist()
    }

    @Test fun missionTabListsServerMissionsBySectionAndOpensDetail() {
        openHome()
        compose.onNodeWithTag("tabMission").performClick()
        waitTag("missionList")
        waitMission(APP_MISSION_9101)
        compose.onNodeWithTag("mission-$APP_MISSION_9101").performClick()
        waitTag("missionDetail")
        compose.onNodeWithTag("missionProofAction").assertExists()
        Espresso.pressBack()
        waitTag("missionList")
        Espresso.pressBack()
        waitTag("mapRoomLabel")
        compose.onNodeWithTag("missionList").assertDoesNotExist()
    }

    @Test fun wholeMissionCardIsTappable() {
        // 글이 짧아도(한국어) 카드 오른쪽 끝까지 눌린다. 예전에는 글자 너비만 눌렸다.
        openHome()
        compose.onNodeWithTag("tabMission").performClick()
        waitTag("missionList")
        waitMission(APP_MISSION_9101)
        compose.onNodeWithTag("mission-$APP_MISSION_9101").performTouchInput { click(Offset(width - 12f, centerY)) }
        waitTag("missionDetail")
    }

    @Test fun roomMissionTabShowsOnlyThatRoomsMissionsAndExpiredScope() {
        openRoomMissions()
        compose.onNodeWithText("서버 친구 미션").assertExists()
        compose.onNodeWithText("서버 앱 미션 9102").assertDoesNotExist()
        assertTrue(TestMissionCalls.roomCalls.all { it.first == 9101L })
        compose.onNodeWithTag("roomMissionsScopeExpired").performClick()
        waitText("지난 미션 9101")
        compose.onNodeWithText("서버 친구 미션").assertDoesNotExist()
    }

    @Test fun sendMissionToMemberCreatesAndRefreshesRoomList() {
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNodeWithTag("recipient-1").assertDoesNotExist() // 본인은 대상이 아님
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("recipient-8").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recipient-8").performClick()
        compose.onNode(contentField).performTextInput("테스트 미션")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("rewardPlus").performClick()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        waitTag("roomDetail")
        compose.onNodeWithTag("roomTab-Mission").performClick()
        waitText("테스트 미션")
        val (roomId, body) = TestMissionCalls.createRequests.single()
        assertEquals(9101L, roomId); assertEquals(8L, body.assigneeUserId); assertEquals(60, body.rewardCoins)
        compose.onNodeWithTag("sendRoomMission").assertDoesNotExist()
    }

    @Test fun sendMissionToWholeRoomOmitsAssignee() {
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNode(contentField).performTextInput("전체 미션")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        waitTag("roomDetail")
        compose.onNodeWithTag("roomTab-Mission").performClick()
        waitText("전체 미션")
        assertNull(TestMissionCalls.createRequests.single().second.assigneeUserId)
    }

    @Test fun sendMissionValidationBlocksRequest() {
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        compose.onNodeWithTag("sendMissionContentError").assertExists()
        assertTrue(TestMissionCalls.createRequests.isEmpty())
    }

    @Test fun sendMissionNetworkErrorShowsUnknownOutcomeAndSendsOnce() {
        TestMissionCalls.createFailure = java.io.IOException("lost")
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNode(contentField).performTextInput("유실 미션")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        waitTag("sendMissionOutcomeUnknown")
        assertEquals(1, TestMissionCalls.createRequests.size)
        compose.onNodeWithTag("sendRoomMission").assertExists()
    }

    /** 나를 차단한 멤버에게 보내면 서버가 403 CANNOT_SEND_MISSION(api.md 13.2). 서버 문구는 한국어로만 오므로 앱 문구를 보여 준다. */
    private fun sendMissionToAMemberWhoBlockedMe(expected: String) {
        TestMissionCalls.createFailure = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                """{"code":"CANNOT_SEND_MISSION","message":"이 멤버에게는 미션을 보낼 수 없습니다."}""".toResponseBody("application/json".toMediaType()),
            ),
        )
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNode(contentField).performTextInput("차단된 미션")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        waitText(expected)
        compose.onNodeWithTag("sendRoomMission").assertExists()
    }

    @Test fun sendMissionToAMemberWhoBlockedMeShowsAMessage() = sendMissionToAMemberWhoBlockedMe("이 멤버에게는 미션을 보낼 수 없습니다.")

    @Test fun inEnglishSendMissionToAMemberWhoBlockedMeIsInEnglish() {
        compose.startInLanguage("en")
        sendMissionToAMemberWhoBlockedMe("You can't send a mission to this member.")
    }

    @Test fun rewardCanBeTypedValidatedAndSyncedWithButtons() {
        openRoomMissions()
        compose.onNodeWithTag("roomSendMission").performClick()
        waitTag("sendRoomMission")
        compose.onNode(contentField).performTextInput("직접 입력 미션")
        val reward = compose.onNodeWithTag("rewardValue")
        reward.performTextReplacement("55")
        compose.onNodeWithTag("rewardHint").assertExists()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        assertTrue(TestMissionCalls.createRequests.isEmpty())
        compose.onNodeWithTag("rewardPlus").performClick()
        reward.assertTextContains("60")
        reward.performTextReplacement("120")
        compose.onNodeWithTag("rewardMinus").performClick()
        reward.assertTextContains("110")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("sendMissionSubmit").performClick()
        waitTag("roomDetail")
        assertEquals(110, TestMissionCalls.createRequests.single().second.rewardCoins)
    }

    @Test fun connectedMissionScreensHideSampleBanner() {
        openHome()
        compose.onNodeWithTag("tabMission").performClick()
        waitTag("missionList")
        compose.onNodeWithText(compose.activity.getString(R.string.sample_data_banner)).assertDoesNotExist()
    }
}
