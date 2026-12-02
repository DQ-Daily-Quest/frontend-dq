
package com.dailyquest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.dailyquest.app.ui.village.VillageMap
import com.dailyquest.app.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.ui.room.LocalMyRooms
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.HomeHeader
import com.dailyquest.app.ui.components.Medium
import com.dailyquest.app.ui.components.Scope
import com.dailyquest.app.ui.components.Tab
import com.dailyquest.app.ui.components.TabBar
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors

/** 마을 지도가 보이는 높이(디자인 폭 390 기준). 이 아래부터 바텀시트가 시작한다. */
private const val VILLAGE_VIEWPORT_DESIGN_HEIGHT = 490f

/** 배경 하늘색. 스크롤했을 때 헤더 뒤를 덮는 막에 쓴다. */
private val VILLAGE_SKY = Color(0xFF99CEC5)

/** 01 · 홈 · 우리만 (마을 지도) */
@Composable
fun HomeScreen() {
    val nav = LocalNav.current

    val vm = LocalMyRooms.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val rooms = ui.rooms
    val mapRooms = ui.pageRooms
    // 마을 지도의 세로 스크롤. 바텀시트 안쪽 스크롤과는 별개 영역이라 서로 간섭하지 않는다.
    val villageScroll = rememberScrollState()

    // 페이지를 바꾸면 해당 페이지의 마을 맨 위부터 보이게 한다.
    LaunchedEffect(ui.currentPage) {
        villageScroll.scrollTo(0)
    }

    // 방 상세·생성·참여는 서버 연동 전이므로 안내만 표시한다. 서버 roomId를 Mock 화면으로 넘기지 않는다.
    var notice by remember { mutableStateOf<String?>(null) }

    DqScreen(statusBarPadding = false) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val s = maxWidth.value / 390f
            val density = LocalDensity.current
            val villageViewport = (VILLAGE_VIEWPORT_DESIGN_HEIGHT * s).dp

            // 마을 지도: 방 수만큼 집이 생기고, 많으면 아래로 늘어나 세로로 스크롤한다. 바텀시트 위쪽 영역에서만 보인다.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(villageViewport)
                    .verticalScroll(villageScroll)
                    .testTag("villageScroll")
            ) {
                VillageMap(
                    rooms = mapRooms,
                    scrollState = villageScroll,
                    viewportHeight = villageViewport,
                    onRoomClick = { roomId -> nav.navigate(Routes.room(roomId)) },
                )
            }

            // 스크롤해서 집이 헤더(로고·알림·탭) 밑으로 올라가면 하늘색으로 덮어 글자가 겹쳐 보이지 않게 한다. 맨 위에서는 보이지 않는다.
            var headerPx by remember { mutableIntStateOf(0) }
            val veilAlpha by remember { derivedStateOf { (villageScroll.value / (48f * density.density)).coerceIn(0f, 1f) } }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { headerPx.toDp() } + 28.dp)
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(0f to VILLAGE_SKY, 0.82f to VILLAGE_SKY, 1f to VILLAGE_SKY.copy(alpha = 0f)),
                            alpha = veilAlpha,
                        )
                    }
            )

            Box(Modifier.fillMaxWidth().onSizeChanged { headerPx = it.height }) {
                HomeHeader(scope = Scope.Private)
            }

            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height((490 * s).dp))

                // 바텀시트
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .shadow(
                            10.dp,
                            RoundedCornerShape(
                                topStart = 26.dp,
                                topEnd = 26.dp
                            ),
                            spotColor = Color.Black.copy(alpha = 0.2f)
                        )
                        .background(
                            DQColors.White,
                            RoundedCornerShape(
                                topStart = 26.dp,
                                topEnd = 26.dp
                            )
                        ),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 9.dp)
                            .size(40.dp, 4.dp)
                            .background(
                                DQColors.Handle,
                                RoundedCornerShape(2.dp)
                            )
                    )

                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 24.dp,
                                bottom = 24.dp
                            )
                    ) {
                        // 방이 많아지면 마을이 늘어나 스크롤로 모두 본다. 개수는 서버 목록 그대로 센다.
                        Txt(stringResource(R.string.home_my_rooms_count_fmt, rooms.size), size = 12f, weight = Medium,
                            modifier = Modifier.padding(bottom = 12.dp).testTag("myRoomsCount"))
                        if (ui.pageCount > 1) {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Btn(
                                    stringResource(R.string.home_prev),
                                    Modifier.width(78.dp).height(34.dp),
                                    style = BtnStyle.Outline,
                                    size = 12f,
                                    enabled = ui.hasPrev,
                                ) { vm.prevPage() }
                                Txt(
                                    stringResource(R.string.home_page_info_fmt, ui.currentPage + 1, ui.pageCount),
                                    size = 12f,
                                    weight = Medium,
                                    modifier = Modifier.testTag("myRoomsPageInfo"),
                                )
                                Btn(
                                    stringResource(R.string.home_next),
                                    Modifier.width(78.dp).height(34.dp),
                                    style = BtnStyle.Outline,
                                    size = 12f,
                                    enabled = ui.hasNext,
                                ) { vm.nextPage() }
                            }
                        }
                        when {
                            ui.initialLoading -> Txt(stringResource(R.string.home_loading_rooms), size = 12f,
                                modifier = Modifier.padding(bottom = 12.dp))
                            ui.error != null -> Row(
                                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Txt(ui.error ?: "", size = 12f, color = DQColors.Orange, modifier = Modifier.weight(1f))
                                Btn(stringResource(R.string.common_retry), Modifier.width(88.dp).height(34.dp), style = BtnStyle.Outline, size = 12f) {
                                    if (ui.loaded) vm.refresh() else vm.retry()
                                }
                            }
                            ui.isEmpty -> Txt(stringResource(R.string.home_empty_rooms), size = 12f,
                                modifier = Modifier.padding(bottom = 12.dp))
                        }
                        // 방 만들기 및 초대코드 참여 버튼
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Btn(
                                stringResource(R.string.home_create_room),
                                Modifier.weight(1f).height(44.dp),
                                size = 14f
                            ) {
                                nav.navigate(Routes.createRoom(isPublic = false))
                            }

                            Btn(
                                stringResource(R.string.home_join_by_code),
                                Modifier.weight(1f).height(44.dp),
                                style = BtnStyle.Outline,
                                size = 14f
                            ) {
                                nav.navigate(Routes.JOIN_ROOM)
                            }
                        }
                        HomeMissionSection()
                    }
                }

                TabBar(Tab.Home)
            }
        }
    }

    notice?.let { msg ->
        AlertDialog(
            onDismissRequest = { notice = null },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text(stringResource(R.string.common_confirm)) } },
            containerColor = DQColors.White
        )
    }
}

/** 지도 위 방 라벨 한 줄 폭 상한. 인접한 집 라벨과 겹치지 않고 지도 폭(390)을 넘지 않게 한다. */
internal val MAP_LABEL_MAX_WIDTH = 136.dp

private val MAP_LABEL_BG = Color(0xFFFFFBEE).copy(alpha = 0.92f)

/**
 * 마을 지도의 방 라벨: 방 이름과 인원을 하나의 얇은 아이보리 반투명 알약으로 합친다(테두리 없음, 은은한 그림자).
 * 방 이름이 길면 말줄임표로 줄이고 인원은 항상 보이게 둔다.
 */
@Composable
internal fun MapRoomLabel(name: String, memberCount: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .widthIn(max = MAP_LABEL_MAX_WIDTH)
            .shadow(2.dp, shape, spotColor = Color.Black.copy(alpha = 0.10f))
            .background(MAP_LABEL_BG, shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .testTag("mapRoomLabel"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Txt(name, size = 12f, weight = Bold, color = DQColors.InkGreen, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
        Txt("·", size = 12f, color = DQColors.Muted)
        DqIcon(R.drawable.ic_users, 12.dp)
        Txt(stringResource(R.string.members_count_fmt, memberCount), size = 11f, weight = Bold, color = DQColors.InkGreen, maxLines = 1, modifier = Modifier.testTag("mapRoomMembers"))
    }
}

@Composable
internal fun SheetHead(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(22.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        content()
    }
}
