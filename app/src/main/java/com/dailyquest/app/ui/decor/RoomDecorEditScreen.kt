package com.dailyquest.app.ui.decor

import androidx.compose.ui.semantics.Role
import com.dailyquest.app.R
import com.dailyquest.app.ui.components.LocalDqToast
import com.dailyquest.app.ui.components.DqDialogButton
import com.dailyquest.app.ui.components.DqIconBadge
import com.dailyquest.app.ui.components.DqPopup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import com.dailyquest.app.data.assets.BundledAssets
import com.dailyquest.app.data.avatar.PngFormat
import com.dailyquest.app.data.decor.AvailableFurniture
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import com.dailyquest.app.data.decor.Cell
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.theme.DQColors

/**
 * 방 꾸미기 편집 화면 (STEP 10-6, 3D 방 4단계에서 3D로). 방 화면의 "방 꾸미기" 버튼으로 연다.
 * 내 방(개인 방)도 같은 화면이다([DecorEditUiState.myRoom], 마이페이지에서 연다). 제목과 안내 문구만 다르다.
 *
 * - 위: 3D 방(10×8, [Room3dView]). 가구를 누르면 고르고, 잡고 끌면 칸에 맞춰 옮겨진다. 두 손가락으로 확대, 확대한 뒤 빈 곳을 끌면 화면 이동.
 * - 가운데: 선택한 가구의 돌리기·빼기, 겹침·방 밖 개수.
 * - 아래: 놓을 수 있는 가구 목록(바닥·벽 제외). 누르면 방 가운데 가까운 빈자리에 놓인다. 남은 개수를 보여준다.
 * - 오른쪽 위 "저장"(STEP 10-7): 바뀐 것이 있을 때만 켜진다. 저장할 때 3D 방을 사진으로 찍어 올리고(방 목록 카드용, API 8.2) 방 화면으로 돌아간다.
 * - 저장하지 않고 나가려 하면(위 뒤로 버튼·기기 뒤로 버튼) 확인을 묻는다.
 */
@Composable
fun RoomDecorEditScreen(vm: RoomDecorEditViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val images = container.decorImages ?: remember { DecorImages.source(context) }
    val roomController = remember { Room3dController() }
    // 방 사진은 화면의 3D를 찍으므로 화면 쪽 코루틴(그리기 시계가 있음)에서 찍는다.
    val captureScope = rememberCoroutineScope()
    val capture: suspend () -> ByteArray? = {
        captureScope.async {
            val shot = roomController.capture() ?: return@async null
            withContext(Dispatchers.Default) {
                RoomThumbnail.fromRoomView(shot, DQColors.Soft.toArgb()).also { shot.recycle() }
            }
        }.await()
    }

    val nav = LocalNav.current
    var askLeave by remember { mutableStateOf(false) }
    val localizedMessage = ui.message?.let { localizeDecorMessage(it) }

    // 앱 알림(상점 등과 같은 모양). 앱 전체에 하나라서 저장 뒤 방 화면으로 돌아가도 계속 보인다.
    val toast = LocalDqToast.current
    LaunchedEffect(ui.message, localizedMessage) {
        ui.message?.let {
            toast.show(localizedMessage ?: it, isError = ui.messageIsError)
            vm.consumeMessage()
        }
    }
    LaunchedEffect(ui.saved) {
        if (ui.saved) {
            vm.consumeSaved()
            nav.popBackStack()
        }
    }
    // 바뀐 것이 있으면 나가기 전에 묻는다. 저장 중에는 응답을 기다린다.
    val leave: () -> Unit = {
        when {
            ui.saving -> Unit
            ui.dirty -> askLeave = true
            else -> { nav.popBackStack() }
        }
    }
    BackHandler(enabled = ui.dirty || ui.saving) { leave() }

    if (askLeave) {
        // 저장하지 않고 나가기 확인(QA 디자인): 되돌리기 아이콘, 계속 꾸미기(초록)·저장하지 않고 나가기(빨간 테두리)를 위아래로.
        DqPopup(onDismiss = { askLeave = false }, tag = "decorLeaveDialog") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                DqIconBadge(R.drawable.ic_refresh, DQColors.InkGreen)
                Txt(
                    stringResource(R.string.room_decor_leave_title), size = 20f, weight = Bold, color = DQColors.InkGreen, align = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Txt(
                    stringResource(R.string.room_decor_leave_body),
                    size = 13.5f, color = DQColors.Ink, align = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
                )
                DqDialogButton(stringResource(R.string.room_decor_leave_cancel), Modifier.padding(top = 20.dp).fillMaxWidth().testTag("decorLeaveCancel")) { askLeave = false }
                val leaveShape = RoundedCornerShape(14.dp)
                Box(
                    Modifier.padding(top = 10.dp).fillMaxWidth().height(50.dp).clip(leaveShape).background(DQColors.White)
                        .border(1.dp, DQColors.Danger.copy(alpha = 0.7f), leaveShape)
                        .clickable(role = Role.Button) { askLeave = false; nav.popBackStack() }
                        .testTag("decorLeaveConfirm"),
                    contentAlignment = Alignment.Center,
                ) { Txt(stringResource(R.string.room_decor_leave_confirm), size = 15f, weight = Bold, color = DQColors.Danger) }
            }
        }
    }

    DqScreen {
        Column(Modifier.fillMaxSize().navigationBarsPadding().testTag("decorEdit")) {
            NavHeader(
                if (ui.myRoom) stringResource(R.string.room_decor_edit_title_my) else stringResource(R.string.my_room_customize),
                onBack = leave,
                right = {
                    Btn(
                        if (ui.saving) stringResource(R.string.common_saving) else stringResource(R.string.common_save),
                        Modifier.width(72.dp).height(34.dp).testTag("decorSave"),
                        size = 13f, enabled = ui.canSave, onClick = { vm.save(capture) },
                    )
                },
            )
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag("decorEditLoading"))
                }
                ui.loadError != null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Txt(ui.loadError.orEmpty(), size = 14f, align = TextAlign.Center, modifier = Modifier.testTag("decorEditError"))
                    Btn(stringResource(R.string.common_retry), Modifier.padding(top = 16.dp).width(160.dp).height(44.dp).testTag("decorEditRetry"), onClick = vm::load)
                }
                else -> EditBody(ui, vm, images, roomController)
            }
        }
    }
}

@Composable
private fun localizeDecorMessage(message: String): String {
    fun parseNameAndCount(raw: String): Pair<String, Int>? {
        val idx = raw.lastIndexOf(':')
        if (idx <= 0 || idx == raw.lastIndex) return null
        return raw.substring(0, idx) to (raw.substring(idx + 1).toIntOrNull() ?: return null)
    }

    return when {
        message == DECOR_MSG_UPDATE_REQUIRED -> stringResource(R.string.room_decor_msg_update_required)
        message == DECOR_MSG_NO_SPACE -> stringResource(R.string.room_decor_msg_no_space)
        message == DECOR_MSG_SAVED -> stringResource(R.string.room_decor_msg_saved)
        message.startsWith(DECOR_MSG_LIMIT_MY_PREFIX) -> {
            val payload = message.removePrefix(DECOR_MSG_LIMIT_MY_PREFIX)
            val (name, count) = parseNameAndCount(payload) ?: return message
            stringResource(R.string.room_decor_msg_limit_my_fmt, name, count)
        }
        message.startsWith(DECOR_MSG_LIMIT_ROOM_PREFIX) -> {
            val payload = message.removePrefix(DECOR_MSG_LIMIT_ROOM_PREFIX)
            val (name, count) = parseNameAndCount(payload) ?: return message
            stringResource(R.string.room_decor_msg_limit_room_fmt, name, count)
        }
        message.startsWith(DECOR_MSG_PROBLEM_COUNT_PREFIX) -> {
            val count = message.removePrefix(DECOR_MSG_PROBLEM_COUNT_PREFIX).toIntOrNull() ?: return message
            stringResource(R.string.room_decor_msg_problem_count_fmt, count)
        }
        else -> message
    }
}

@Composable
private fun EditBody(
    ui: DecorEditUiState,
    vm: RoomDecorEditViewModel,
    images: DecorImageSource,
    roomController: Room3dController,
) {
    val keys = ui.items.map { it.key }
    val selectedIndex = ui.selectedKey?.let { keys.indexOf(it) }?.takeIf { it >= 0 }
    val problemIndices = keys.indices.filterTo(HashSet()) { keys[it] in ui.problemKeys }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().aspectRatio(EDIT_ROOM_ASPECT).testTag("decorEditRoom")) {
            Room3dView(
                roomCode = ui.roomCode,
                furniture = ui.furniture,
                modifier = Modifier.matchParentSize().background(DQColors.Soft),
                zoomable = true,
                selectedIndex = selectedIndex,
                problemIndices = problemIndices,
                // 화면이 최신 목록으로 다시 그려진 뒤의 순번을 쓰도록 매번 현재 상태에서 찾는다.
                onSelect = { index -> vm.select(index?.let { vm.ui.value.items.getOrNull(it)?.key }) },
                onMove = { index, x, y -> vm.ui.value.items.getOrNull(index)?.let { vm.moveTo(it.key, Cell(x, y)) } },
                controller = roomController,
                render3d = LocalAppContainer.current.avatar3dEnabled,
            )
        }

        // 상태 줄: 가구 수, 문제 수, 원래 크기
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(
                buildString {
                    append(stringResource(R.string.room_decor_status_items_fmt, ui.items.size))
                    if (ui.problemKeys.isNotEmpty()) append(stringResource(R.string.room_decor_status_problems_fmt, ui.problemKeys.size))
                },
                size = 12.5f,
                color = if (ui.problemKeys.isEmpty()) DQColors.Muted else DQColors.Orange,
                modifier = Modifier.weight(1f).testTag("decorEditStatus"),
            )
            if (roomController.isZoomed) {
                Btn(stringResource(R.string.room_decor_reset_zoom), Modifier.width(84.dp).height(30.dp).testTag("decorEditResetZoom"), style = BtnStyle.Outline, size = 12f) {
                    roomController.reset()
                }
            }
        }

        // 선택한 가구 도구
        val selected = ui.selected
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp).testTag("decorEditTools"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected == null) {
                Txt(stringResource(R.string.room_decor_tools_help), size = 12f, color = DQColors.Muted)
            } else {
                Txt(selected.item.name, size = 14f, weight = Bold, maxLines = 1, modifier = Modifier.weight(1f).testTag("decorEditSelected"))
                // 위에서 내려다볼 때 반시계(↺)·시계(↻) 방향으로 90도.
                Btn(stringResource(R.string.room_decor_rotate_left), Modifier.width(72.dp).height(36.dp).testTag("decorRotateLeft"), style = BtnStyle.Outline, size = 13f) { vm.rotateSelected(clockwise = false) }
                Btn(stringResource(R.string.room_decor_rotate_right), Modifier.width(84.dp).height(36.dp).testTag("decorRotateRight"), style = BtnStyle.Outline, size = 13f) { vm.rotateSelected(clockwise = true) }
                Btn(stringResource(R.string.room_decor_remove), Modifier.width(64.dp).height(36.dp).testTag("decorRemove"), style = BtnStyle.Outline, size = 13f, onClick = vm::removeSelected)
            }
        }

        Txt(stringResource(R.string.room_decor_add_furniture), size = 14f, weight = Bold, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp))
        val furniture = ui.choices?.furniture.orEmpty()
        if (furniture.isEmpty()) {
            Txt(
                if (ui.myRoom) stringResource(R.string.room_decor_empty_owned)
                else stringResource(R.string.room_decor_empty_members),
                size = 12.5f, color = DQColors.Muted,
                modifier = Modifier.padding(horizontal = 16.dp).testTag("decorTrayEmpty"),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("decorTray"),
            ) {
                items(furniture, key = { it.item.itemId }) { f ->
                    TrayCard(f, ui.remaining(f), images) { vm.add(f) }
                }
            }
        }
    }
}

/** 편집 화면 3D 방 비율(방 화면 크게 보기와 같음). */
private const val EDIT_ROOM_ASPECT = 1080f / 760f

/** 가구 목록 카드 하나: 그림, 이름, 남은 개수. 더 놓을 수 없으면 흐리게(눌러도 이유를 알려준다). */
@Composable
private fun TrayCard(f: AvailableFurniture, remaining: Int, images: DecorImageSource, onAdd: () -> Unit) {
    val usable = f.spec != null && remaining > 0
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(92.dp)
            .clip(shape)
            .border(1.dp, DQColors.Soft, shape)
            .background(DQColors.White, shape)
            .clickable(onClick = onAdd)
            .padding(8.dp)
            .alpha(if (usable) 1f else 0.45f)
            .testTag("decorTray_${f.item.itemId}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DecorThumb(f.item.listImageUrl, images, Modifier.size(64.dp), appUrl = f.item.appThumbUrl)
        Txt(f.item.name, size = 11.5f, maxLines = 1, align = TextAlign.Center)
        Txt(
            when {
                f.spec == null -> stringResource(R.string.room_decor_update_required)
                else -> stringResource(R.string.room_decor_remaining_fmt, remaining)
            },
            size = 11f, color = if (usable) DQColors.Green else DQColors.Muted, weight = Bold,
            modifier = Modifier.testTag("decorTrayRemaining_${f.item.itemId}"),
        )
    }
}

/** 가구 그림을 칸에 잘리지 않게 맞춰 보여준다. 방 그림과 같은 캐시를 쓴다. */
@Composable
fun DecorThumb(url: String?, images: DecorImageSource, modifier: Modifier = Modifier, appUrl: String? = null) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, url, appUrl, images) {
        // 앱 안 썸네일(방 그림 이름 + _thumb.png)을 먼저 찾고(받지 않음), 없으면 서버 주소의 그림.
        value = appUrl?.let { bundledImage(context, it) } ?: url?.let { images.load(it).getOrNull() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
    }
}

/** 앱 안 그림만 읽는다(인터넷 안 씀). 없거나 그림이 아니면 null. */
private suspend fun bundledImage(context: android.content.Context, url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    BundledAssets.get(context).read(url, PngFormat::isPng)
        ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
}
