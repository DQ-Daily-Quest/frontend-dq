
package com.dailyquest.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyquest.app.R
import com.dailyquest.app.data.model.Room
import com.dailyquest.app.data.room.RoomSort
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.room.LocalMyRooms
import com.dailyquest.app.ui.room.LocalPublicRooms
import com.dailyquest.app.ui.room.RoomThumbnailImage
import com.dailyquest.app.ui.room.RoomDetailViewModel
import com.dailyquest.app.ui.room.RoomJoinViewModel
import com.dailyquest.app.ui.room.resolveRoomThumbnailUrl
import com.dailyquest.app.ui.room.roomFallbackHouseDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.ui.components.Black
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Chip
import com.dailyquest.app.data.avatar.PersonFace
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.avatar.rememberRoomOwnerFaces
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.DqImage
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.HomeHeader
import com.dailyquest.app.ui.components.Scope
import com.dailyquest.app.ui.components.Tab
import com.dailyquest.app.ui.components.TabBar
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors
import com.dailyquest.app.ui.theme.NotoSansKr
import com.dailyquest.app.ui.village.villageBackgroundDrawable

// 현재 백엔드에서 지원하는 정렬 방식
private val FILTERS = listOf(RoomSort.POPULARITY, RoomSort.NEWEST)

// 공개방 카드 전용 UI 데이터
private data class PublicRoom(
    val room: Room,
    @DrawableRes val fallbackHouse: Int,
)

private val PUBLIC_CARD_SHAPE = RoundedCornerShape(20.dp)
private val PUBLIC_CARD_IMAGE_SHAPE = RoundedCornerShape(15.dp)
private val PUBLIC_CARD_HEIGHT = 176.dp
private val PUBLIC_CARD_IMAGE_HEIGHT = 98.dp
private val PUBLIC_DECOR_HOUSE_SIZE = androidx.compose.ui.unit.DpSize(78.dp, 62.dp)

// 공개방 대표 이미지는 thumbnailUrl(실제/기본 빈 방 이미지 포함)을 그대로 쓰고,
// URL 비정상·로딩 실패·예상치 못한 null일 때만 roomId 기반 집 에셋으로 대체한다.
// 방장 얼굴은 내가 참여한 방만 보여준다(프로필 얼굴 7단계, rememberRoomOwnerFaces).
private fun createPublicRooms(rooms: List<Room>): List<PublicRoom> =
    rooms.map { room ->
        PublicRoom(room, roomFallbackHouseDrawable(room.roomId))
    }

/** 02 · 홈 · 공개 (다른 마을 구경) */
@Composable
fun HomePublicScreen() {

    val nav = LocalNav.current

    val vm = LocalPublicRooms.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    // 방에서 돌아와 목록이 다시 보이면 다음 입장은 새로운 진입이다(조회수 요청 중복 방지 해제).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onListResumed() }
    val popularLabel = stringResource(R.string.home_filter_popular)
    val newLabel = stringResource(R.string.home_filter_new)
    val filter = if (ui.sort == RoomSort.NEWEST) newLabel else popularLabel
    val query = ui.keyword

    // 미참여 방을 선택했을 때 표시할 미리보기 (서버 목록 데이터만 사용)
    var selectedRoom by remember { mutableStateOf<PublicRoom?>(null) }

    val publicRooms = createPublicRooms(ui.rooms)
    // 참여한 방의 방장 얼굴. 참여하지 않은 방은 서버가 멤버를 주지 않아 얼굴을 띄우지 않는다.
    val ownerFaces = rememberRoomOwnerFaces(ui.rooms)

    DqScreen(statusBarPadding = false) {

        BoxWithConstraints(Modifier.fillMaxSize()) {

            val bandH = (238 * maxWidth.value / 390f).dp

            PublicVillageTopBand(Modifier.fillMaxWidth().height(bandH))

            HomeHeader(scope = Scope.Public)

            Column(Modifier.fillMaxSize()) {

                Spacer(
                    Modifier.height(bandH - 24.dp)
                )

                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(
                            Color(0xFFFFFBF2),
                            RoundedCornerShape(
                                topStart = 26.dp,
                                topEnd = 26.dp
                            )
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 20.dp,
                            bottom = 24.dp
                        ),
                ) {

                    // 검색창
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(
                                DQColors.Soft,
                                RoundedCornerShape(22.dp)
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DqIcon(
                            R.drawable.ic_search,
                            20.dp
                        )

                        Box(Modifier.weight(1f)) {

                            if (query.isEmpty()) {
                                Txt(stringResource(R.string.home_search_hint), size = 13.5f, color = DQColors.Muted)
                            }

                            BasicTextField(
                                value = query,
                                onValueChange = vm::setKeyword,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = NotoSansKr,
                                    fontSize = 13.5.sp,
                                    color = DQColors.Ink
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // 정렬 필터와 방 생성
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FILTERS.forEach { f ->
                                val label = if (f == RoomSort.NEWEST) newLabel else popularLabel
                                Chip(label, label == filter) { vm.setSort(f) }
                            }
                        }
                        Btn(stringResource(R.string.home_create_room), Modifier.height(34.dp).width(104.dp), size = 12f) {
                            nav.navigate(Routes.createRoom(isPublic = true))
                        }
                    }


                    // 공개방 목록
                    Txt(stringResource(R.string.home_public_explore), size = 16f, weight = Bold, modifier = Modifier.padding(top = 16.dp, start = 4.dp))

                    Column(Modifier.fillMaxWidth().testTag("publicRoomList")) {
                    when {
                        ui.initialLoading -> StatusText(stringResource(R.string.home_public_loading))

                        ui.error != null && publicRooms.isEmpty() -> Column(
                            Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Txt(ui.error ?: "", size = 14f, color = DQColors.Muted)
                            Btn(stringResource(R.string.common_retry), Modifier.height(36.dp).width(110.dp), size = 12f) { vm.retry() }
                        }

                        ui.isEmptyForSearch -> StatusText(stringResource(R.string.home_public_empty_search))

                        ui.isEmptyOverall -> StatusText(stringResource(R.string.home_public_empty_all))

                        else -> {
                            ui.error?.let { msg ->
                                Txt(msg, size = 12f, color = DQColors.Orange, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                            }
                            publicRooms.chunked(2).forEach { row ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    row.forEach { item ->
                                        // 내가 참여한 방이면 팝업 없이 바로 들어가고, 아니면 미리보기 팝업(QA 디자인 6단계).
                                        PublicRoomCard(item, ownerFaces, Modifier.weight(1f)) {
                                            if (item.room.joined) vm.enterRoom(item.room.roomId) { nav.navigate(Routes.room(item.room.roomId)) { launchSingleTop = true } }
                                            else selectedRoom = item
                                        }
                                    }
                                    // 홀수 개의 방이 있어도 카드 크기 유지
                                    if (row.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            when {
                                ui.loadingMore -> StatusText(stringResource(R.string.common_loading))
                                ui.loadMoreError != null -> Column(
                                    Modifier.fillMaxWidth().padding(top = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Txt(ui.loadMoreError ?: "", size = 12f, color = DQColors.Orange)
                                    Btn(stringResource(R.string.common_retry), Modifier.height(34.dp).width(110.dp), size = 12f) { vm.loadMore() }
                                }
                                ui.hasNext -> Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                                    Btn(stringResource(R.string.common_view_more), Modifier.height(36.dp).width(110.dp), size = 12f) { vm.loadMore() }
                                }
                            }
                        }
                    }
                    }
                }

                TabBar(Tab.Home)
            }
        }
    }

    // 공개방 상세 미리보기
    selectedRoom?.let { item ->
        RoomPreviewDialog(item.room, item.fallbackHouse, onDismiss = { selectedRoom = null })
    }
}

/**
 * 참여하지 않은 공개방 미리보기 팝업 (QA 디자인 6단계). 상세는 서버(GET /rooms/{id})로 갱신하며 참여 여부는 서버의 myRole로 판단한다.
 * - 입장하기: 참여한 뒤 방으로 들어간다(이미 멤버로 확인되면 참여 요청 없이 들어간다).
 * - 둘러보기: 참여하지 않고 방 화면을 본다(방 그림·공개 정보만, 멤버·미션은 참여 후).
 * - 닫기.
 * 내가 참여한 방은 목록에서 바로 들어가므로 이 팝업이 뜨지 않는다.
 */
@Composable
private fun RoomPreviewDialog(room: Room, @DrawableRes fallbackHouse: Int, onDismiss: () -> Unit) {
    val nav = LocalNav.current
    val vm: RoomDetailViewModel = viewModel(
        key = "preview-${room.roomId}",
        factory = RoomDetailViewModel.Factory(room.roomId, LocalAppContainer.current, withMembers = false),
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (ui.detail != null) vm.refresh() }
    val detail = ui.detail
    val myRooms = LocalMyRooms.current
    val publicRooms = LocalPublicRooms.current
    val join: RoomJoinViewModel = viewModel(
        key = "join-${room.roomId}",
        factory = RoomJoinViewModel.Factory(
            LocalAppContainer.current,
            onChanged = { myRooms.refresh(); publicRooms.refresh() },
            onOutcomeUnknown = { myRooms.refresh() },
        ),
    )
    val joinUi by join.ui.collectAsStateWithLifecycle()
    LaunchedEffect(joinUi.joinedRoomId) {
        val id = joinUi.joinedRoomId ?: return@LaunchedEffect
        join.consumeJoined()
        onDismiss()
        publicRooms.enterRoom(id) { nav.navigate(Routes.room(id)) { launchSingleTop = true } }
    }
    val enter = { onDismiss(); publicRooms.enterRoom(room.roomId) { nav.navigate(Routes.room(room.roomId)) { launchSingleTop = true } } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth().widthIn(max = 420.dp)
                .background(DQColors.White, RoundedCornerShape(24.dp)).padding(20.dp).testTag("publicPreview"),
        ) {
            // 방 그림: 공개 목록 카드와 같은 집 그림과 하늘색 바탕.
            Box(
                Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFDCEFF7), Color(0xFFCDE6B2)))),
                contentAlignment = Alignment.Center,
            ) {
                RoomThumbnailImage(
                    thumbnailUrl = resolveRoomThumbnailUrl(room.thumbnailUrl, detail?.thumbnailUrl),
                    fallbackHouse = fallbackHouse,
                    modifier = Modifier.matchParentSize(),
                )
            }

            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(detail?.name ?: room.name, size = 19f, weight = Bold, color = DQColors.InkGreen, maxLines = 1, modifier = Modifier.weight(1f))
                Row(
                    Modifier.height(26.dp).border(1.dp, DQColors.Line, RoundedCornerShape(13.dp))
                        .background(DQColors.White, RoundedCornerShape(13.dp)).padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DqIcon(R.drawable.ic_globe, 13.dp)
                    Txt(stringResource(R.string.scope_public), size = 11.5f, weight = Bold, color = DQColors.Green)
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                DqIcon(R.drawable.ic_users, 15.dp)
                val count = stringResource(R.string.home_public_members_fmt, detail?.memberCount ?: room.memberCount, detail?.maxMembers ?: room.maxMembers)
                Txt(detail?.owner?.nickname?.let { stringResource(R.string.home_public_members_owner_fmt, count, it) } ?: count, size = 13f, color = DQColors.Muted, modifier = Modifier.testTag("publicPreviewMembers"))
            }
            Txt(
                (detail?.description ?: room.description)?.takeIf { it.isNotBlank() } ?: stringResource(R.string.home_public_default_description),
                size = 13.5f, modifier = Modifier.padding(top = 10.dp),
            )
            val notes = listOfNotNull(
                ui.error,
                stringResource(R.string.home_public_loading_room_info).takeIf { detail == null && ui.error == null },
                joinUi.error,
                stringResource(R.string.join_room_outcome_unknown).takeIf { joinUi.outcomeUnknown },
            )
            notes.forEach { Txt(it, size = 12.5f, color = if (it == ui.error || it == joinUi.error) DQColors.Danger else DQColors.Muted, modifier = Modifier.padding(top = 6.dp)) }

            val shape = RoundedCornerShape(14.dp)
            val retry = ui.error != null && detail == null
            val busy = joinUi.submitting
            Box(
                Modifier.padding(top = 18.dp).fillMaxWidth().height(50.dp).clip(shape)
                    .background(if (busy) DQColors.Line else DQColors.InkGreen)
                    .clickable(enabled = !busy, role = Role.Button) {
                        when {
                            retry -> vm.retry()
                            ui.isMember -> enter()
                            else -> join.joinPublic(room.roomId)
                        }
                    }
                    .testTag("publicJoin"),
                contentAlignment = Alignment.Center,
            ) {
                Txt(
                    when {
                        retry -> stringResource(R.string.common_retry)
                        busy -> stringResource(R.string.home_public_joining)
                        else -> stringResource(R.string.home_public_join)
                    },
                    size = 15f, weight = Bold, color = if (busy) DQColors.Muted else DQColors.White,
                )
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(shape).border(1.dp, DQColors.PrimaryStrong, shape)
                        .clickable(enabled = !busy, role = Role.Button, onClick = enter).testTag("publicBrowse"),
                    contentAlignment = Alignment.Center,
                ) { Txt(stringResource(R.string.home_public_browse), size = 14.5f, weight = Bold, color = DQColors.InkGreen) }
                Box(
                    Modifier.weight(1f).height(48.dp).clip(shape).border(1.dp, DQColors.Line, shape)
                        .clickable(enabled = !busy, role = Role.Button, onClick = onDismiss).testTag("publicClose"),
                    contentAlignment = Alignment.Center,
                ) { Txt(stringResource(R.string.common_close), size = 14.5f, weight = Bold, color = DQColors.Muted) }
            }
        }
    }
}

@Composable
private fun PublicVillageTopBand(modifier: Modifier = Modifier) {
    Box(modifier) {
        DqImage(
            villageBackgroundDrawable(),
            Modifier.matchParentSize().testTag("publicVillageBg"),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x220A2D1B),
                            Color(0x110B2216),
                            Color(0x05FFFDF4),
                            Color(0x66FFFBF2),
                            Color(0xD9FFFBF2)
                        )
                    )
                )
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(118.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x52FFFBF2),
                            Color(0xDEFFFBF2)
                        )
                    )
                )
        )
        VillageDecorHouse(
            roomId = 9001L,
            alpha = 0.68f,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 26.dp)
                .size(PUBLIC_DECOR_HOUSE_SIZE.width, PUBLIC_DECOR_HOUSE_SIZE.height)
        )
        VillageDecorHouse(
            roomId = 9002L,
            alpha = 0.84f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 28.dp)
                .size(84.dp, 66.dp)
        )
        VillageDecorHouse(
            roomId = 9003L,
            alpha = 0.74f,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 124.dp, bottom = 14.dp)
                .size(74.dp, 58.dp)
        )
    }
}

@Composable
private fun VillageDecorHouse(roomId: Long, alpha: Float, modifier: Modifier = Modifier) {
    Box(
        modifier,
        contentAlignment = Alignment.BottomCenter,
    ) {
        DqImage(
            roomFallbackHouseDrawable(roomId),
            Modifier
                .alpha(alpha)
                .matchParentSize(),
            scale = ContentScale.Fit,
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x18FFF9E5),
                            Color(0x36FFF6DD)
                        )
                    )
                )
        )
    }
}

@Composable
private fun StatusText(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
        Txt(text, size = 14f, color = DQColors.Muted)
    }
}

/** 공개방 카드 */
@Composable
private fun PublicRoomCard(
    r: PublicRoom,
    ownerFaces: Map<Long, PersonFace?>,
    modifier: Modifier,
    onClick: () -> Unit
) {

    Column(
        modifier
            .height(PUBLIC_CARD_HEIGHT)
            .shadow(
                6.dp,
                PUBLIC_CARD_SHAPE,
                spotColor = DQColors.Shadow.copy(alpha = 0.2f)
            )
            .clip(PUBLIC_CARD_SHAPE)
            .background(Color(0xFFFFFAEF))
            .border(
                1.dp,
                Color(0xFFE9E2CC),
                PUBLIC_CARD_SHAPE
            )
            .clickable(onClick = onClick),
    ) {

        Box(
            Modifier
                .padding(start = 7.dp, end = 7.dp, top = 7.dp)
                .fillMaxWidth()
                .height(PUBLIC_CARD_IMAGE_HEIGHT)
                .clip(PUBLIC_CARD_IMAGE_SHAPE)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFB6DBD5),
                            Color(0xFFD9E9C0)
                        )
                    )
                ),
            contentAlignment = Alignment.TopStart,
        ) {
            RoomThumbnailImage(
                thumbnailUrl = r.room.thumbnailUrl,
                fallbackHouse = r.fallbackHouse,
                Modifier
                    .matchParentSize()
                    .testTag("publicRoomHouse-${r.room.roomId}"),
                fallbackTestTag = "publicRoomHouseFallback-${r.room.roomId}",
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Transparent, Color(0x3D273112))
                        )
                    )
            )

            // 방장 얼굴: 내가 참여한 방만(목록에 있음). 참여하지 않은 방은 비워 둔다.
            if (r.room.roomId in ownerFaces) {
                ProfileFace(
                    ownerFaces[r.room.roomId], 30.dp,
                    Modifier.align(Alignment.TopStart).padding(7.dp).testTag("publicRoomOwner-${r.room.roomId}"),
                    contentDescription = stringResource(R.string.home_public_owner_avatar_desc),
                )
            }

            // 인기방 표시
            if (r.room.isHot) {

                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .background(
                            Color(0xFFFFE6D5),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(
                            horizontal = 6.dp,
                            vertical = 3.dp
                        )
                ) {
                    Txt(
                        stringResource(R.string.home_public_hot),
                        size = 9f,
                        weight = Bold,
                        color = DQColors.Orange
                    )
                }
            }
        }

        // 방 이름
        Txt(
            r.room.name,
            size = 13.5f,
            weight = Bold,
            maxLines = 1,
            modifier = Modifier.padding(
                start = 11.dp,
                end = 11.dp,
                top = 8.dp,
            )
        )

        // 멤버 수 및 참여 여부
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Txt(
                stringResource(R.string.home_public_members_short_fmt, r.room.memberCount, r.room.maxMembers),
                size = 11f,
                color = DQColors.Muted,
                modifier = Modifier.weight(1f)
            )

            Txt(
                if (r.room.joined) {
                    stringResource(R.string.home_public_status_joined)
                } else if (
                    r.room.memberCount >= r.room.maxMembers.toLong()
                ) {
                    stringResource(R.string.home_public_status_full)
                } else {
                    stringResource(R.string.home_public_status_not_joined)
                },
                size = 10.8f,
                weight = Bold,
                color = if (r.room.joined) {
                    DQColors.Green
                } else {
                    DQColors.Muted
                }
            )
        }
    }
}
