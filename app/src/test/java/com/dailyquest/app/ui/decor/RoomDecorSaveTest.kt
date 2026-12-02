package com.dailyquest.app.ui.decor

import com.dailyquest.app.KoStrings
import com.dailyquest.app.data.decor.AvailableFurniture
import com.dailyquest.app.data.decor.Cell
import com.dailyquest.app.data.decor.DecorChoices
import com.dailyquest.app.data.decor.DecorItem
import com.dailyquest.app.data.decor.DecorUser
import com.dailyquest.app.data.decor.KeptPlacement
import com.dailyquest.app.data.decor.FrontRoomCatalog
import com.dailyquest.app.data.decor.FrontRoomDecor
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import kotlinx.coroutines.CompletableDeferred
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
import java.io.File

/** 저장(STEP 10-7, 4-4에서 10×8 방 + 방 사진): 보내는 내용, 겹침이면 막기, 실패해도 편집 유지, 중복 저장 막기, 방 사진 올리기, 방 화면 다시 받기. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomDecorSaveTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val catalog = FrontRoomCatalog.parse(File("src/main/assets/" + FrontRoomCatalog.ASSET_PATH).readText())
    private val defaultRoom = DecorItem(138, "기본 방", "FLOOR", "room_16x16", "https://s3/room.png")
    private fun item(id: Long, code: String) = DecorItem(id, code, "DESK", code, "https://s3/$code.png")
    private val desk = AvailableFurniture(item(142, "desk_oak"), catalog.furniture("desk_oak"), 2, 0, emptyList())
    private val chair = AvailableFurniture(item(143, "chair_sage"), catalog.furniture("chair_sage"), 1, 0, emptyList())
    private val kept = KeptPlacement(item(900, "new_2027"), 0.5, 0.5, 3, 0, "앱이 모르는 가구")

    private val saves = mutableListOf<Pair<FrontRoomDecor, DecorItem?>>()
    /** 저장마다 보낸 방 사진 주소. */
    private val sentThumbs = mutableListOf<String?>()
    private val uploads = mutableListOf<ByteArray>()
    private var uploadResult: ApiResult<String> = ApiResult.Success("https://s3/rooms/1_thumb.jpg")
    private var gate: CompletableDeferred<Unit>? = null
    private var result: (FrontRoomDecor) -> ApiResult<FrontRoomDecor> = { sent ->
        ApiResult.Success(sent.copy(background = sent.background ?: defaultRoom, updatedBy = DecorUser(1, "나")))
    }

    private fun newVm() = RoomDecorEditViewModel(
        10, catalog,
        loadDecor = { ApiResult.Success(FrontRoomDecor(10, null, emptyList(), kept = listOf(kept))) },
        loadChoices = { ApiResult.Success(DecorChoices(defaultRoom, listOf(defaultRoom), listOf(desk, chair))) },
        saveDecor = { decor, bg, thumb -> saves += decor to bg; sentThumbs += thumb; gate?.await(); result(decor) },
        uploadThumbnail = { uploads += it; uploadResult },
    )

    private val photo = byteArrayOf(1, 2, 3)

    @Test fun nothingChangedMeansSaveIsOff() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        assertFalse(vm.ui.value.canSave)
        vm.save()
        advanceUntilIdle()
        assertTrue(saves.isEmpty())
    }

    @Test fun saveSendsLayoutKeptPlacementsAndDefaultBackground() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.add(chair)
        assertTrue(vm.ui.value.canSave)
        vm.save()
        advanceUntilIdle()

        val (sent, bg) = saves.single()
        assertEquals(10L, sent.roomId)
        assertNull("한 번도 저장 안 한 방", sent.background)
        assertEquals("배경이 없으면 기본 방을 보낸다", defaultRoom, bg)
        assertEquals(listOf(142L, 143L), sent.furniture.map { it.item.itemId })
        assertEquals("앱이 그릴 수 없는 배치도 그대로 보낸다", listOf(kept), sent.kept)

        val s = vm.ui.value
        assertTrue(s.saved)
        assertFalse("저장한 뒤에는 바뀐 것이 없다", s.dirty)
        assertFalse(s.saving)
        assertEquals(defaultRoom, s.background)
        assertEquals(DECOR_MSG_SAVED, s.message)
        assertEquals("방을 저장했어요.", KoStrings.get("room_decor_msg_saved"))
        assertFalse("성공은 초록 알림", s.messageIsError)
        assertNull(s.selectedKey)
    }

    @Test fun overlappingFurnitureBlocksSaveAndSelectsTheProblem() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.add(chair)
        val (d, c) = vm.ui.value.items
        vm.moveTo(c.key, Cell(d.placement.gridX, d.placement.gridY))
        vm.select(null)
        vm.save()
        advanceUntilIdle()
        assertTrue("서버로 보내지 않는다", saves.isEmpty())
        assertEquals("첫 번째 문제 가구를 선택해 보여 준다", d.key, vm.ui.value.selectedKey)
        assertEquals("${DECOR_MSG_PROBLEM_COUNT_PREFIX}2", vm.ui.value.message)
        assertTrue(KoStrings.get("room_decor_msg_problem_count_fmt").contains("%1\$d개를 먼저 옮겨"))
        assertTrue("빨간 알림", vm.ui.value.messageIsError)
    }

    @Test fun failureKeepsEditsAndShowsServerMessage() = runTest(dispatcher) {
        val msg = "오크 서랍 책상은(는) 멤버 보유 수(1)를 넘겨 배치할 수 없습니다."
        result = { ApiResult.Failure(ApiException.Http(403, ApiErrorCode.ITEM_NOT_OWNED_IN_ROOM, msg, "")) }
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save()
        advanceUntilIdle()
        val s = vm.ui.value
        assertEquals(msg, s.message)
        assertTrue("실패는 빨간 알림", s.messageIsError)
        assertFalse(s.saved)
        assertFalse(s.saving)
        assertTrue("편집한 내용은 그대로", s.dirty)
        assertEquals(1, s.items.size)
        assertTrue("다시 저장할 수 있다", s.canSave)
    }

    @Test fun cannotSaveTwiceWhileSaving() = runTest(dispatcher) {
        gate = CompletableDeferred()
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.ui.value.saving)
        assertFalse(vm.ui.value.canSave)
        vm.save()
        advanceUntilIdle()
        assertEquals(1, saves.size)
        gate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.ui.value.saved)
    }

    @Test fun editingAfterSaveIsDirtyAgain() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save()
        advanceUntilIdle()
        vm.consumeSaved()
        assertFalse(vm.ui.value.dirty)
        vm.add(chair)
        assertTrue(vm.ui.value.dirty)
    }

    // ---- 방 사진 (API 8.2)

    @Test fun savePhotographsUploadsAndSendsTheRoomPicture() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save { photo }
        advanceUntilIdle()
        assertEquals(listOf(photo.toList()), uploads.map { it.toList() })
        assertEquals(listOf<String?>("https://s3/rooms/1_thumb.jpg"), sentThumbs)
        assertTrue(vm.ui.value.saved)
    }

    @Test fun photoProblemsStillSaveTheLayoutWithoutPicture() = runTest(dispatcher) {
        // 올리기 실패
        uploadResult = ApiResult.Failure(ApiException.Network(java.io.IOException("offline")))
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save { photo }
        advanceUntilIdle()
        assertEquals("사진 없이 저장(예전 사진 유지)", listOf<String?>(null), sentThumbs)
        assertTrue(vm.ui.value.saved)

        // 찍기 실패(3D가 안 그려짐)·찍다가 오류: 올리지 않고 저장
        vm.consumeSaved()
        vm.add(chair)
        vm.save { null }
        advanceUntilIdle()
        vm.consumeSaved()
        vm.add(desk)
        vm.save { throw IllegalStateException("화면 없음") }
        advanceUntilIdle()
        assertEquals(1, uploads.size)
        assertEquals(listOf<String?>(null, null, null), sentThumbs)
        assertEquals(3, saves.size)
    }

    @Test fun retryAfterFailedSaveReusesTheUploadedPictureUntilLayoutChanges() = runTest(dispatcher) {
        result = { ApiResult.Failure(ApiException.Network(java.io.IOException("offline"))) }
        val vm = newVm()
        advanceUntilIdle()
        vm.add(desk)
        vm.save { photo }
        advanceUntilIdle()
        vm.save { photo }
        advanceUntilIdle()
        assertEquals("같은 배치면 다시 올리지 않는다", 1, uploads.size)
        assertEquals(listOf<String?>("https://s3/rooms/1_thumb.jpg", "https://s3/rooms/1_thumb.jpg"), sentThumbs)

        vm.rotateSelected()
        vm.save { photo }
        advanceUntilIdle()
        assertEquals("배치가 바뀌면 새로 찍어 올린다", 2, uploads.size)
    }

    @Test fun nothingIsPhotographedWhenSaveIsBlocked() = runTest(dispatcher) {
        val vm = newVm()
        advanceUntilIdle()
        var shots = 0
        vm.save { shots++; photo } // 바뀐 것 없음
        vm.add(desk)
        vm.add(chair)
        val (d, c) = vm.ui.value.items
        vm.moveTo(c.key, Cell(d.placement.gridX, d.placement.gridY))
        vm.save { shots++; photo } // 겹침
        advanceUntilIdle()
        assertEquals(0, shots)
        assertTrue(uploads.isEmpty())
    }

    @Test fun roomPictureFitsInside4by3WithMargin() {
        // 방 그림 비율(1080×617)은 가로가 꽉 차고 위아래가 남는다
        val (l, t, r, b) = RoomThumbnail.fit(1080, 617).toList()
        assertEquals(RoomThumbnail.MARGIN, l)
        assertEquals(RoomThumbnail.WIDTH - RoomThumbnail.MARGIN, r)
        assertTrue(t > RoomThumbnail.MARGIN && b < RoomThumbnail.HEIGHT - RoomThumbnail.MARGIN)
        assertTrue("세로 가운데", kotlin.math.abs(t - (RoomThumbnail.HEIGHT - b)) <= 1)
        assertEquals(1080.0 / 617, (r - l).toDouble() / (b - t), 0.01)
        // 세로로 긴 그림은 세로가 꽉 찬다
        val (_, t2, _, b2) = RoomThumbnail.fit(300, 600).toList()
        assertEquals(RoomThumbnail.MARGIN to RoomThumbnail.HEIGHT - RoomThumbnail.MARGIN, t2 to b2)
    }

    @Test fun roomCardReloadsWhenShownAgainOnlyAfterFirstLoad() = runTest(dispatcher) {
        var loads = 0
        val card = RoomDecorViewModel(10) { loads++; ApiResult.Success(FrontRoomDecor(10, null, emptyList())) }
        card.onResume() // 멤버 여부를 모를 때는 받지 않는다
        advanceUntilIdle()
        assertEquals(0, loads)
        card.setAccess(isMember = true, canViewDecor = true)
        advanceUntilIdle()
        assertEquals(1, loads)
        card.onResume() // 편집 화면에서 돌아옴
        advanceUntilIdle()
        assertEquals(2, loads)
    }
}
