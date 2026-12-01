package com.dailyquest.app.ui.decor

import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.safety.NotReadyUserSafety
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.safety.UserSafety
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** 다른 사람 방의 신고·차단 (사용자 신고·차단 1단계). */
@OptIn(ExperimentalCoroutinesApi::class)
class UserSafetyViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class FakeSafety(var result: ApiResult<Unit> = ApiResult.Success(Unit)) : UserSafety {
        override val ready = true
        val calls = mutableListOf<String>()
        override suspend fun report(userId: Long, reason: ReportReason): ApiResult<Unit> { calls += "report:$userId:${reason.code}"; return result }
        override suspend fun block(userId: Long): ApiResult<Unit> { calls += "block:$userId"; return result }
    }

    @Test fun `서버가 연결되기 전에는 보내지 않고 준비 중이라고 알린다`() = runTest(dispatcher) {
        val vm = UserSafetyViewModel(7, "test101", NotReadyUserSafety)
        vm.openReport()
        assertEquals(SafetyDialog.REPORT, vm.ui.value.dialog)
        vm.chooseReason(ReportReason.SPAM)
        vm.confirmReport()
        advanceUntilIdle()
        assertNull("창은 닫는다", vm.ui.value.dialog)
        assertTrue(vm.ui.value.message!!.contains("준비"))
        vm.consumeMessage()

        vm.openBlock()
        vm.confirmBlock()
        advanceUntilIdle()
        assertTrue(vm.ui.value.message!!.contains("준비"))
        assertFalse("차단하지 않았다", vm.ui.value.blocked)
    }

    @Test fun `사유를 고르지 않으면 신고하지 않는다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = UserSafetyViewModel(7, "test101", safety)
        vm.openReport()
        vm.confirmReport()
        advanceUntilIdle()
        assertTrue(safety.calls.isEmpty())
        assertEquals(SafetyDialog.REPORT, vm.ui.value.dialog)
    }

    @Test fun `신고하면 고른 사유로 보내고 초록 알림`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = UserSafetyViewModel(7, "test101", safety)
        vm.openReport()
        vm.chooseReason(ReportReason.ABUSE)
        vm.confirmReport()
        advanceUntilIdle()
        assertEquals(listOf("report:7:ABUSE"), safety.calls)
        assertNull(vm.ui.value.dialog)
        assertEquals("신고했어요. 확인한 뒤 조치할게요.", vm.ui.value.message)
        assertFalse(vm.ui.value.messageIsError)
        assertFalse("신고만 하면 방에 그대로 있다", vm.ui.value.blocked)
    }

    @Test fun `다시 신고 창을 열면 사유가 비어 있다`() {
        val vm = UserSafetyViewModel(7, "test101", FakeSafety())
        vm.openReport()
        vm.chooseReason(ReportReason.OTHER)
        vm.dismiss()
        vm.openReport()
        assertNull(vm.ui.value.reason)
    }

    @Test fun `차단하면 보내고 방에서 나간다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = UserSafetyViewModel(7, "test101", safety)
        vm.openBlock()
        vm.confirmBlock()
        advanceUntilIdle()
        assertEquals(listOf("block:7"), safety.calls)
        assertTrue(vm.ui.value.blocked)
        assertEquals("test101님을 차단했어요.", vm.ui.value.message)
    }

    @Test fun `실패하면 창을 그대로 두고 빨간 알림`() = runTest(dispatcher) {
        val safety = FakeSafety(ApiResult.Failure(ApiException.Network(IOException("offline"))))
        val vm = UserSafetyViewModel(7, "test101", safety)
        vm.openBlock()
        vm.confirmBlock()
        advanceUntilIdle()
        assertEquals("다시 누를 수 있게 창은 그대로", SafetyDialog.BLOCK, vm.ui.value.dialog)
        assertTrue(vm.ui.value.messageIsError)
        assertFalse(vm.ui.value.blocked)
        assertFalse(vm.ui.value.sending)
    }
}
