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

/** 마이 → 차단 관리 (사용자 신고·차단 S-4). */
@OptIn(ExperimentalCoroutinesApi::class)
class BlockedUsersViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val a = BlockedUser(7, "서버방장", null, "2026-12-02T01:00:00Z")
    private val b = BlockedUser(8, "서버멤버", null, "2026-12-01T01:00:00Z")

    private class FakeSafety(
        var list: ApiResult<List<BlockedUser>>,
        var unblockResult: ApiResult<Unit> = ApiResult.Success(Unit),
    ) : UserSafety {
        val calls = mutableListOf<String>()
        override suspend fun report(target: ReportTarget, targetId: Long, reason: ReportReason, detail: String?) = ApiResult.Success(Unit)
        override suspend fun block(userId: Long) = ApiResult.Success(Unit)
        override suspend fun unblock(userId: Long): ApiResult<Unit> { calls += "unblock:$userId"; return unblockResult }
        override suspend fun blocks(): ApiResult<List<BlockedUser>> { calls += "list"; return list }
    }

    private var changed = 0

    @Test fun `목록을 받는다`() = runTest(dispatcher) {
        val vm = BlockedUsersViewModel(FakeSafety(ApiResult.Success(listOf(a, b)))) { changed++ }
        vm.load()
        advanceUntilIdle()
        assertTrue(vm.ui.value.loaded)
        assertEquals("서버 순서(최근 차단 순) 그대로", listOf(7L, 8L), vm.ui.value.items.map { it.userId })
    }

    @Test fun `목록을 못 받으면 안내하고 다시 받을 수 있다`() = runTest(dispatcher) {
        val safety = FakeSafety(ApiResult.Failure(ApiException.Network(IOException("offline"))))
        val vm = BlockedUsersViewModel(safety) { changed++ }
        vm.load()
        advanceUntilIdle()
        assertFalse(vm.ui.value.loaded)
        assertTrue(vm.ui.value.error!!.contains("네트워크"))
        safety.list = ApiResult.Success(listOf(a))
        vm.load()
        advanceUntilIdle()
        assertTrue(vm.ui.value.loaded)
        assertNull(vm.ui.value.error)
        assertEquals(listOf(7L), vm.ui.value.items.map { it.userId })
    }

    @Test fun `차단을 풀면 목록에서 빼고 알리고 인증 목록을 다시 받게 한다`() = runTest(dispatcher) {
        val safety = FakeSafety(ApiResult.Success(listOf(a, b)))
        val vm = BlockedUsersViewModel(safety) { changed++ }
        vm.load()
        advanceUntilIdle()
        vm.unblock(a)
        assertTrue("푸는 중", 7L in vm.ui.value.unblocking)
        vm.unblock(a) // 두 번 눌러도 한 번
        advanceUntilIdle()
        assertEquals(listOf("list", "unblock:7"), safety.calls)
        assertEquals(listOf(8L), vm.ui.value.items.map { it.userId })
        assertTrue(vm.ui.value.unblocking.isEmpty())
        assertEquals("서버방장님 차단을 풀었어요.", vm.ui.value.message)
        assertFalse(vm.ui.value.messageIsError)
        assertEquals("차단을 풀면 그 사람 인증이 다시 보인다", 1, changed)
    }

    @Test fun `풀기에 실패하면 목록 그대로 빨간 알림`() = runTest(dispatcher) {
        val safety = FakeSafety(ApiResult.Success(listOf(a)), unblockResult = ApiResult.Failure(ApiException.Network(IOException("offline"))))
        val vm = BlockedUsersViewModel(safety) { changed++ }
        vm.load()
        advanceUntilIdle()
        vm.unblock(a)
        advanceUntilIdle()
        assertEquals(listOf(7L), vm.ui.value.items.map { it.userId })
        assertTrue(vm.ui.value.messageIsError)
        assertTrue(vm.ui.value.unblocking.isEmpty())
        assertEquals(0, changed)
    }
}
