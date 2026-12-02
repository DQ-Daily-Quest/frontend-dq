package com.dailyquest.app.ui.decor

import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.safety.BlockedUser
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.safety.ReportTarget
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

/** 다른 사람 방의 신고·차단 (사용자 신고·차단, api.md 13장). */
@OptIn(ExperimentalCoroutinesApi::class)
class UserSafetyViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class FakeSafety(var result: ApiResult<Unit> = ApiResult.Success(Unit)) : UserSafety {
        val calls = mutableListOf<String>()
        override suspend fun report(target: ReportTarget, targetId: Long, reason: ReportReason, detail: String?): ApiResult<Unit> {
            calls += "report:$target:$targetId:${reason.code}:${detail.orEmpty()}"
            return result
        }
        override suspend fun block(userId: Long): ApiResult<Unit> { calls += "block:$userId"; return result }
        override suspend fun unblock(userId: Long): ApiResult<Unit> { calls += "unblock:$userId"; return result }
        override suspend fun blocks(): ApiResult<List<BlockedUser>> = ApiResult.Success(emptyList())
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

    @Test fun `사용자 신고는 고른 사유와 설명으로 보내고 접수됐다고 알린다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = UserSafetyViewModel(7, "test101", safety)
        vm.openReport()
        vm.chooseReason(ReportReason.HARASSMENT)
        vm.editDetail("계속 괴롭혀요")
        vm.confirmReport()
        advanceUntilIdle()
        assertEquals(listOf("report:USER:7:HARASSMENT:계속 괴롭혀요"), safety.calls)
        assertNull(vm.ui.value.dialog)
        assertEquals("신고가 접수됐어요.", vm.ui.value.message)
        assertFalse(vm.ui.value.messageIsError)
        assertFalse("신고만 하면 방에 그대로 있다", vm.ui.value.blocked)
    }

    @Test fun `설명은 500자까지, 다시 열면 사유와 설명이 비어 있다`() {
        val vm = UserSafetyViewModel(7, "test101", FakeSafety())
        vm.openReport()
        vm.editDetail("가".repeat(700))
        assertEquals(500, vm.ui.value.detail.length)
        vm.chooseReason(ReportReason.OTHER)
        vm.dismiss()
        vm.openReport()
        assertNull(vm.ui.value.reason)
        assertEquals("", vm.ui.value.detail)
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
