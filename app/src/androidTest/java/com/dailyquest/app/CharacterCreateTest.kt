package com.dailyquest.app

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/**
 * STEP 9-9 캐릭터 만들기 (FakeApi 기반).
 * 성별이 없는 계정으로 앱을 켜면 로그인 직후 캐릭터 만들기 화면으로 가고, 고른 성별을 서버에 확정한 뒤 다음 화면으로 넘어간다.
 * 테스트 앱은 3D를 끄므로 미리보기는 빈 상자다(3D 모습은 debug.Avatar3dTestScreenTest가 확인한다).
 */
class CharacterCreateTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            TestRoomCalls.reset()
            TestAvatarCalls.reset()
            TestAvatarCalls.gender = null   // 캐릭터가 없는 계정으로 시작
        }
    }).around(compose)

    @After fun resetFakeServer() { TestRoomCalls.reset(); TestAvatarCalls.reset() }

    @Before
    fun forceKoreanLocale() {
        AppLocaleManager.setLocale(InstrumentationRegistry.getInstrumentation().targetContext, "ko")
        compose.waitForIdle()
    }

    private fun waitTag(tag: String) = compose.waitUntil(5_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitText(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitCatalog() = waitText("01")

    @Test fun accountWithoutCharacterStartsAtCharacterCreation() {
        waitTag("characterStart")
        compose.onNodeWithText(compose.activity.getString(R.string.auth_avatar_create_title)).assertExists()
        compose.onNodeWithTag("characterPreview").assertExists()
    }

    @Test fun choosingGirlAndStartingSetsGenderAndMovesOn() {
        waitTag("characterStart")
        compose.onNodeWithTag("characterGender_FEMALE").performClick()
        compose.onNodeWithTag("characterSkin_BROWN").performClick()
        compose.onNodeWithTag("characterStart").assertIsEnabled().performClick()

        // 테스트 앱의 로그인 후 첫 화면(개발용 Catalog)으로 넘어간다
        waitCatalog()
        assertEquals(listOf("FEMALE"), TestAvatarCalls.genderRequests.toList())
        assertEquals("FEMALE", TestAvatarCalls.gender)
    }

    @Test fun defaultChoiceIsBoy() {
        waitTag("characterStart")
        compose.onNodeWithTag("characterStart").performClick()

        waitCatalog()
        assertEquals(listOf("MALE"), TestAvatarCalls.genderRequests.toList())
    }

    @Test fun failureShowsMessageAndStaysToRetry() {
        waitTag("characterStart")
        TestAvatarCalls.genderFailure = java.io.IOException("offline")
        compose.onNodeWithTag("characterStart").performClick()

        waitTag("characterError")
        compose.onNodeWithTag("characterStart").assertIsEnabled()
        // 다시 누르면 성공해서 넘어간다
        compose.onNodeWithTag("characterStart").performClick()
        waitCatalog()
        assertEquals(2, TestAvatarCalls.genderRequests.size)
    }
}
