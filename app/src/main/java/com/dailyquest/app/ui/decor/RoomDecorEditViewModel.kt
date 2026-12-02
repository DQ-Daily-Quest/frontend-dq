package com.dailyquest.app.ui.decor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dailyquest.app.data.auth.AppContainer
import com.dailyquest.app.data.decor.AvailableFurniture
import com.dailyquest.app.data.decor.Cell
import com.dailyquest.app.data.decor.DecorChoices
import com.dailyquest.app.data.decor.DecorErrorMessages
import com.dailyquest.app.data.decor.DecorItem
import com.dailyquest.app.data.decor.FrontLayout
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontPlacement
import com.dailyquest.app.data.decor.FrontRoom
import com.dailyquest.app.data.decor.FrontRoomCatalog
import com.dailyquest.app.data.decor.FrontRoomDecor
import com.dailyquest.app.data.decor.KeptPlacement
import com.dailyquest.app.data.remote.ApiResult
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val DECOR_MSG_UPDATE_REQUIRED = "__decor_msg_update_required__"
const val DECOR_MSG_LIMIT_MY_PREFIX = "__decor_msg_limit_my__:"
const val DECOR_MSG_LIMIT_ROOM_PREFIX = "__decor_msg_limit_room__:"
const val DECOR_MSG_NO_SPACE = "__decor_msg_no_space__"
const val DECOR_MSG_PROBLEM_COUNT_PREFIX = "__decor_msg_problem_count__:"
const val DECOR_MSG_SAVED = "__decor_msg_saved__"

/** 편집 중인 가구 하나. [key]는 화면 안에서만 쓰는 번호다(같은 가구를 여러 개 놓아도 구분). */
data class EditItem(val key: Long, val item: DecorItem, val placement: FrontPlacement)

/** 꾸미기 편집 화면 상태 (STEP 10-6, 3D 방 4단계에서 10×8 방으로). */
data class DecorEditUiState(
    val loading: Boolean = true,
    /** 처음 불러오기 실패. 화면 전체에 다시 시도를 보여준다. */
    val loadError: String? = null,
    val roomId: Long = 0,
    /** 내 방(개인 방) 편집인지. 아니면 그룹 방([roomId]). 안내 문구가 달라진다. */
    val myRoom: Boolean = false,
    val background: DecorItem? = null,
    val items: List<EditItem> = emptyList(),
    /** 앱이 그릴 수 없어 그대로 두는 배치. 개수 제한 계산에 포함한다. */
    val kept: List<KeptPlacement> = emptyList(),
    val choices: DecorChoices? = null,
    val selectedKey: Long? = null,
    /** 놓을 수 없는 가구(겹침·방 밖)의 [EditItem.key]. */
    val problemKeys: Set<Long> = emptySet(),
    /** 불러온 뒤 바뀐 것이 있는지. 저장 버튼·나가기 확인에 쓴다. */
    val dirty: Boolean = false,
    /** 한 번 보여 줄 안내. 보여 준 뒤 [RoomDecorEditViewModel.consumeMessage]로 지운다. */
    val message: String? = null,
    /** [message]가 실패·경고 안내인지(빨간 알림). 저장 성공만 false. */
    val messageIsError: Boolean = false,
    /** 저장 요청 중(사진 찍기·올리기 포함). 저장 버튼을 막는다. */
    val saving: Boolean = false,
    /** 저장 성공. 화면이 방 화면으로 돌아간 뒤 [RoomDecorEditViewModel.consumeSaved]로 지운다. */
    val saved: Boolean = false,
) {
    /** 저장 버튼을 누를 수 있는지. 바뀐 것이 있고 저장 중이 아니어야 한다. 겹침이 있어도 누를 수는 있다(누르면 어디가 문제인지 알려 준다). */
    val canSave: Boolean get() = dirty && !saving && !loading && loadError == null

    val selected: EditItem? get() = items.firstOrNull { it.key == selectedKey }

    /** 앱이 그릴 방 코드(서버 기본 방이면 새 방). */
    val roomCode: String get() = FrontRoom.drawCode(background?.code)

    /** [Room3dView]에 넘길 가구 목록 (순서 = [items] 순서). */
    val furniture: List<FrontPlacedFurniture> get() = items.map { FrontPlacedFurniture(it.item, it.placement) }

    /** 같은 가구를 지금 몇 개 놓았는지(그릴 수 없는 보관 배치 포함). */
    fun placedCount(itemId: Long): Int = items.count { it.item.itemId == itemId } + kept.count { it.item.itemId == itemId }

    /** 더 놓을 수 있는 개수. 멤버 중 가진 사람 수까지 놓을 수 있다(서버 규칙). */
    fun remaining(f: AvailableFurniture): Int = (f.ownerCount - placedCount(f.item.itemId)).coerceAtLeast(0)
}

/**
 * 방 꾸미기 편집 상태. 10×8 방([FrontRoomCatalog])에 가구를 넣고 옮기고 돌리고 빼서 저장한다.
 * 저장할 때 방 사진([save]의 `capture`)을 찍어 올리고 그 주소를 같이 보낸다(백엔드 API 8.2). 사진이 실패해도 배치는 저장한다.
 */
class RoomDecorEditViewModel(
    /** 그룹 방 번호. 내 방([myRoom])이면 0(쓰지 않음). */
    private val roomId: Long,
    private val catalog: FrontRoomCatalog,
    private val loadDecor: suspend (Long) -> ApiResult<FrontRoomDecor>,
    private val loadChoices: suspend (Long) -> ApiResult<DecorChoices>,
    /** (방, 배경이 없을 때 보낼 기본 방, 방 사진 주소 — null이면 보내지 않아 예전 사진 유지) */
    private val saveDecor: suspend (FrontRoomDecor, DecorItem?, String?) -> ApiResult<FrontRoomDecor> = { _, _, _ -> error("저장이 연결되지 않았습니다") },
    /** 방 사진(JPG)을 올리고 저장에 보낼 주소를 받는다. */
    private val uploadThumbnail: suspend (ByteArray) -> ApiResult<String> = { error("사진 올리기가 연결되지 않았습니다") },
    /** 내 방(개인 방) 편집. 불러오기·저장 함수는 [MyRoomFactory]가 내 방 API로 넘긴다. */
    private val myRoom: Boolean = false,
) : ViewModel() {
    private val _ui = MutableStateFlow(DecorEditUiState(roomId = roomId, myRoom = myRoom))
    val ui: StateFlow<DecorEditUiState> = _ui.asStateFlow()
    private var nextKey = 1L
    /** 불러온 직후 배치. 바뀐 것이 있는지 비교할 때 쓴다. */
    private var original: List<Snapshot> = emptyList()
    /** 마지막으로 올린 방 사진(그때의 배치 → 주소). 저장이 실패해 다시 누를 때 같은 배치면 다시 올리지 않는다. */
    private var uploaded: Pair<List<Snapshot>, String>? = null

    private data class Snapshot(val itemId: Long, val x: Int, val y: Int, val rotation: Int)

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, loadError = null) }
            val (decor, choices) = coroutineScope {
                val d = async { loadDecor(roomId) }
                val c = async { loadChoices(roomId) }
                d.await() to c.await()
            }
            when {
                decor is ApiResult.Failure -> _ui.update { it.copy(loading = false, loadError = DecorErrorMessages.forApi(decor.error)) }
                choices is ApiResult.Failure -> _ui.update { it.copy(loading = false, loadError = DecorErrorMessages.forApi(choices.error)) }
                decor is ApiResult.Success && choices is ApiResult.Success -> {
                    val items = decor.value.furniture.map { EditItem(nextKey++, it.item, it.placement) }
                    original = items.snapshot()
                    _ui.value = DecorEditUiState(
                        loading = false,
                        roomId = roomId,
                        myRoom = myRoom,
                        background = decor.value.background,
                        items = items,
                        kept = decor.value.kept,
                        choices = choices.value,
                    ).withChecks()
                }
            }
        }
    }

    /** 가구 목록에서 하나를 골라 방 가운데 가까운 빈자리에 놓고 선택한다. */
    fun add(f: AvailableFurniture) {
        val s = _ui.value
        val spec = f.spec
        when {
            spec == null -> message(DECOR_MSG_UPDATE_REQUIRED)
            s.remaining(f) <= 0 -> message(
                if (myRoom) "$DECOR_MSG_LIMIT_MY_PREFIX${f.item.name}:${f.ownerCount}"
                else "$DECOR_MSG_LIMIT_ROOM_PREFIX${f.item.name}:${f.ownerCount}",
            )
            else -> {
                val spot = FrontLayout.findFreeSpot(catalog, s.items.map { it.placement }, spec)
                if (spot == null) {
                    message(DECOR_MSG_NO_SPACE)
                } else {
                    val item = EditItem(nextKey++, f.item, spot)
                    update { it.copy(items = it.items + item, selectedKey = item.key) }
                }
            }
        }
    }

    /** 가구를 누르면 선택, 빈 곳을 누르면 선택 해제(null). */
    fun select(key: Long?) {
        if (_ui.value.selectedKey != key) _ui.update { it.copy(selectedKey = key) }
    }

    /** 끄는 중: 시작 칸을 바꾼다. 겹쳐도 일단 옮기고 빨간색으로 보여준다(3D 화면은 방 밖으로 끌지 못하게 막는다). */
    fun moveTo(key: Long, start: Cell) {
        val target = _ui.value.items.firstOrNull { it.key == key } ?: return
        if (target.placement.gridX == start.x && target.placement.gridY == start.y) return
        update { s -> s.copy(items = s.items.map { if (it.key == key) it.copy(placement = it.placement.copy(gridX = start.x, gridY = start.y)) else it }) }
    }

    /**
     * 선택한 가구를 90도 돌린다([FrontLayout.rotate]: 가운데를 지키고 방 안으로).
     * [clockwise]면 "오른쪽으로 돌리기"(위에서 볼 때 시계 방향), 아니면 "왼쪽으로 돌리기".
     */
    fun rotateSelected(clockwise: Boolean = false) {
        val sel = _ui.value.selected ?: return
        val turned = FrontLayout.rotate(catalog, sel.placement, clockwise)
        update { s -> s.copy(items = s.items.map { if (it.key == sel.key) it.copy(placement = turned) else it }) }
    }

    fun removeSelected() {
        val key = _ui.value.selectedKey ?: return
        update { s -> s.copy(items = s.items.filterNot { it.key == key }, selectedKey = null) }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun consumeSaved() = _ui.update { it.copy(saved = false) }

    /**
     * 방 전체를 저장한다.
     * - 겹치거나 방 밖인 가구가 있으면 보내지 않고, 첫 번째 문제 가구를 선택해 알려 준다(서버는 칸 겹침을 검사하지 않는다).
     * - [capture]로 방 사진(JPG)을 찍어 올리고 그 주소를 같이 보낸다. 못 찍거나 올리지 못하면 주소 없이 저장한다(예전 사진 유지).
     * - 성공하면 서버가 저장한 결과로 화면을 다시 채우고 [DecorEditUiState.saved]를 켠다.
     * - 실패하면 편집한 내용을 그대로 두고 안내한다. 개수 초과(403)는 서버 문구에 가구 이름이 들어 있다.
     */
    fun save(capture: (suspend () -> ByteArray?)? = null) {
        val s = _ui.value
        if (!s.canSave) return
        if (s.problemKeys.isNotEmpty()) {
            val first = s.items.first { it.key in s.problemKeys }
            _ui.update {
                it.copy(
                    selectedKey = first.key,
                    message = "$DECOR_MSG_PROBLEM_COUNT_PREFIX${s.problemKeys.size}",
                    messageIsError = true,
                )
            }
            return
        }
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val layout = s.items.snapshot().sortedWith(SNAPSHOT_ORDER)
            val thumbnailUrl = uploaded?.takeIf { it.first == layout }?.second
                ?: capture?.let { runCatching { it() }.getOrNull() }
                    ?.let { bytes -> (runCatching { uploadThumbnail(bytes) }.getOrNull() as? ApiResult.Success)?.value }
                    ?.also { uploaded = layout to it }
            val decor = FrontRoomDecor(roomId, s.background, s.furniture, s.kept)
            when (val r = saveDecor(decor, s.choices?.defaultBackground, thumbnailUrl)) {
                is ApiResult.Success -> {
                    val items = r.value.furniture.map { EditItem(nextKey++, it.item, it.placement) }
                    original = items.snapshot()
                    uploaded = null
                    _ui.update {
                        it.copy(
                            saving = false, saved = true, message = DECOR_MSG_SAVED,
                            messageIsError = false,
                            background = r.value.background, items = items, kept = r.value.kept, selectedKey = null,
                        ).withChecks()
                    }
                }
                is ApiResult.Failure -> _ui.update { it.copy(saving = false, message = DecorErrorMessages.forApi(r.error), messageIsError = true) }
            }
        }
    }

    private fun message(text: String) = _ui.update { it.copy(message = text, messageIsError = true) }

    private fun update(change: (DecorEditUiState) -> DecorEditUiState) = _ui.update { change(it).withChecks() }

    /** 겹침·방 밖 검사와 바뀜 여부를 다시 계산한다. */
    private fun DecorEditUiState.withChecks(): DecorEditUiState {
        val bad = FrontLayout.problems(catalog, items.map { it.placement })
        return copy(
            problemKeys = bad.mapTo(HashSet()) { items[it].key },
            dirty = items.snapshot().sortedWith(SNAPSHOT_ORDER) != original.sortedWith(SNAPSHOT_ORDER),
        )
    }

    private fun List<EditItem>.snapshot() = map { Snapshot(it.item.itemId, it.placement.gridX, it.placement.gridY, it.placement.rotation.degrees) }

    class Factory(
        private val container: AppContainer,
        private val roomId: Long,
        private val catalog: FrontRoomCatalog,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = RoomDecorEditViewModel(
            roomId, catalog,
            loadDecor = { container.decorRepository.loadFront(it, catalog) },
            loadChoices = { container.decorRepository.available(it, catalog) },
            saveDecor = { decor, defaultBackground, thumbnailUrl ->
                container.decorRepository.saveFront(decor, catalog, defaultBackground, thumbnailUrl)
            },
            uploadThumbnail = { container.decorRepository.uploadRoomThumbnail(it) },
        ) as T
    }

    /** 내 방(개인 방) 편집. 내 방 API(`/users/me/decorations`)로 읽고 저장한다. 방 사진은 그룹 방과 같이 올린다. */
    class MyRoomFactory(
        private val container: AppContainer,
        private val catalog: FrontRoomCatalog,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = RoomDecorEditViewModel(
            roomId = 0, catalog = catalog,
            loadDecor = { container.decorRepository.loadMine(catalog) },
            loadChoices = { container.decorRepository.availableMine(catalog) },
            saveDecor = { decor, defaultBackground, thumbnailUrl ->
                container.decorRepository.saveMine(decor, catalog, defaultBackground, thumbnailUrl)
            },
            uploadThumbnail = { container.decorRepository.uploadRoomThumbnail(it) },
            myRoom = true,
        ) as T
    }

    private companion object {
        val SNAPSHOT_ORDER = compareBy<Snapshot>({ it.itemId }, { it.x }, { it.y }, { it.rotation })
    }
}
