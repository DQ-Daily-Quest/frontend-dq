package com.dailyquest.app.ui.safety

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

/** 신고·차단 공용 상태 (사용자 신고·차단 S-2·S-3, api.md 13장). 사람 방·인증 상세·피드·방 메뉴가 함께 쓴다. */
@OptIn(ExperimentalCoroutinesApi::class)
class SafetyViewModelTest {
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

    private var changed = 0
    private fun vm(safety: UserSafety) = SafetyViewModel(safety) { changed++ }

    @Test fun `사유를 고르지 않으면 신고하지 않는다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = vm(safety)
        vm.openReport(ReportTarget.USER, 7, "test101님을 신고할까요?")
        vm.confirm()
        advanceUntilIdle()
        assertTrue(safety.calls.isEmpty())
        assertEquals(SafetyRequest.Report(ReportTarget.USER, 7, "test101님을 신고할까요?"), vm.ui.value.request)
    }

    @Test fun `사람 신고는 사유·설명으로 보내고 접수됐다고 알린다, 목록은 그대로`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = vm(safety)
        vm.openReport(ReportTarget.USER, 7, "t")
        vm.chooseReason(ReportReason.HARASSMENT)
        vm.editDetail("계속 괴롭혀요")
        vm.confirm()
        advanceUntilIdle()
        assertEquals(listOf("report:USER:7:HARASSMENT:계속 괴롭혀요"), safety.calls)
        assertNull(vm.ui.value.request)
        assertEquals("신고가 접수됐어요.", vm.ui.value.message)
        assertFalse(vm.ui.value.messageIsError)
        assertEquals(SafetyDone.Reported(ReportTarget.USER, 7), vm.ui.value.done)
        assertEquals("사람·방 신고는 화면에 변화가 없어 목록을 다시 받지 않는다", 0, changed)
    }

    @Test fun `인증 신고는 목록을 다시 받게 한다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = vm(safety)
        vm.openReport(ReportTarget.PROOF, 55, "이 인증을 신고할까요?")
        vm.chooseReason(ReportReason.SEXUAL)
        vm.confirm()
        advanceUntilIdle()
        assertEquals(listOf("report:PROOF:55:SEXUAL:"), safety.calls)
        assertEquals(SafetyDone.Reported(ReportTarget.PROOF, 55), vm.ui.value.done)
        assertEquals("신고한 인증은 내 피드·승인 대기에서 빠진다", 1, changed)
        vm.consumeDone()
        assertNull(vm.ui.value.done)
    }

    @Test fun `방 신고`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = vm(safety)
        vm.openReport(ReportTarget.ROOM, 9101, "이 방을 신고할까요?")
        vm.chooseReason(ReportReason.SPAM)
        vm.confirm()
        advanceUntilIdle()
        assertEquals(listOf("report:ROOM:9101:SPAM:"), safety.calls)
        assertEquals(0, changed)
    }

    @Test fun `설명은 500자까지, 다시 열면 사유와 설명이 비어 있다`() {
        val vm = vm(FakeSafety())
        vm.openReport(ReportTarget.USER, 7, "t")
        vm.editDetail("가".repeat(700))
        assertEquals(500, vm.ui.value.detail.length)
        vm.chooseReason(ReportReason.OTHER)
        vm.dismiss()
        vm.openReport(ReportTarget.PROOF, 1, "t")
        assertNull(vm.ui.value.reason)
        assertEquals("", vm.ui.value.detail)
    }

    @Test fun `차단하면 보내고 목록을 다시 받게 한다`() = runTest(dispatcher) {
        val safety = FakeSafety()
        val vm = vm(safety)
        vm.openBlock(7, "test101")
        vm.confirm()
        advanceUntilIdle()
        assertEquals(listOf("block:7"), safety.calls)
        assertEquals(SafetyDone.Blocked(7), vm.ui.value.done)
        assertEquals("test101님을 차단했어요.", vm.ui.value.message)
        assertEquals("차단한 사람의 인증은 내 피드·승인 대기에서 빠진다", 1, changed)
    }

    @Test fun `실패하면 창을 그대로 두고 빨간 알림`() = runTest(dispatcher) {
        val safety = FakeSafety(ApiResult.Failure(ApiException.Network(IOException("offline"))))
        val vm = vm(safety)
        vm.openBlock(7, "test101")
        vm.confirm()
        advanceUntilIdle()
        assertEquals("다시 누를 수 있게 창은 그대로", SafetyRequest.Block(7, "test101"), vm.ui.value.request)
        assertTrue(vm.ui.value.messageIsError)
        assertNull(vm.ui.value.done)
        assertFalse(vm.ui.value.sending)
        assertEquals(0, changed)
    }
}
