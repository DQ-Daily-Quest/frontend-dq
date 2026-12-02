package com.dailyquest.app.ui.village

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.data.avatar.MapFaces
import com.dailyquest.app.data.avatar.PersonFace
import com.dailyquest.app.data.model.Room
import com.dailyquest.app.ui.avatar.MapRoomFaces
import com.dailyquest.app.ui.avatar.rememberMapPersonFaces
import com.dailyquest.app.ui.components.Scaled
import com.dailyquest.app.ui.components.at
import com.dailyquest.app.ui.screens.MapRoomLabel
import kotlin.math.roundToInt

/** 배경 이미지가 조각 사이에서 비쳐 보이지 않게 깔아 두는 잔디색. */
private val GRASS = Color(0xFFCDDB6E)

/**
 * 비공개 홈의 마을 지도: 배경 위에 방마다 집 한 채(집 그림 + 멤버 얼굴 + 방 이름·인원)를 놓는다.
 * 방이 [VillageLayout.BASE_CAPACITY]채를 넘으면 배경이 아래로 늘어나고, 호출한 쪽의 세로 스크롤([scrollState])로 모두 볼 수 있다.
 * 화면 밖 집은 그리지 않고, 멤버 얼굴도 보이는 집 것만 받는다.
 *
 * @param viewportHeight 이 지도가 화면에서 보이는 높이(스크롤 영역의 높이).
 */
@Composable
fun VillageMap(
    rooms: List<Room>,
    scrollState: ScrollState,
    viewportHeight: Dp,
    onRoomClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val houses = remember(rooms) { VillageLayout.arrange(rooms) }
    val units = VillageLayout.extensionUnits(houses.size)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val s = maxWidth.value / VillageLayout.DESIGN_WIDTH
        val density = LocalDensity.current.density
        val visible by remember(houses, s, viewportHeight) {
            derivedStateOf {
                VillageLayout.visibleHouses(houses, scrollState.value / (density * s), viewportHeight.value / s)
            }
        }
        val faces = rememberVillageFaces(visible.map { it.room })
        val personFaces = rememberMapPersonFaces(faces)

        Scaled(VillageLayout.DESIGN_WIDTH, VillageLayout.contentHeightDp(houses.size)) {
            VillageBackground(units)
            visible.forEach { house ->
                key(house.room.roomId) {
                    VillageHouseCell(house, faces[house.room.roomId], personFaces) { onRoomClick(house.room.roomId) }
                }
            }
        }
    }
}

/** 배경 조각들을 이어 그린다. 늘린 구간은 이음새 행이 같도록 위아래를 뒤집어 붙인다([VillageLayout.bgPieces]). */
@Composable
private fun VillageBackground(units: Int) {
    val bitmap: ImageBitmap = ImageBitmap.imageResource(villageBackgroundDrawable())
    val pieces = remember(units) { VillageLayout.bgPieces(units) }
    val height = VillageLayout.contentHeightDp(0) + units * VillageLayout.UNIT_DP
    Canvas(Modifier.size(VillageLayout.DESIGN_WIDTH.dp, height.dp).background(GRASS).testTag("villageBackground")) {
        val width = size.width.roundToInt()
        pieces.forEach { p ->
            val top = (p.dstTopDp * density).roundToInt()
            // 조각 사이에 실선이 생기지 않게 1px 겹쳐 그린다.
            val bottom = (p.dstBottomDp * density).roundToInt() + 1
            val draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                drawImage(
                    bitmap,
                    srcOffset = IntOffset(0, p.srcTop),
                    srcSize = IntSize(bitmap.width, p.srcBottom - p.srcTop),
                    dstOffset = IntOffset(0, top),
                    dstSize = IntSize(width, bottom - top),
                    filterQuality = FilterQuality.Medium,
                )
            }
            if (p.flipped) withTransform({ scale(1f, -1f, Offset(0f, (top + bottom) / 2f)) }) { draw() } else draw()
        }
    }
}

/**
 * 집 한 채. 집 그림을 가운데, 그 앞(아래)에 멤버 얼굴 줄과 방 이름·인원 라벨을 둔다.
 * 얼굴 줄이 집 아랫단을 조금만 덮고, 라벨은 얼굴 줄 아래라 지붕과 집 몸통은 가리지 않는다.
 * 집 그림·얼굴·라벨 어디를 눌러도 방 상세로 간다.
 */
@Composable
private fun VillageHouseCell(
    house: VillageHouse,
    faces: MapFaces?,
    personFaces: Map<Long, PersonFace?>,
    onClick: () -> Unit,
) {
    val room = house.room
    val houseContentDesc = stringResource(R.string.village_house_content_desc_fmt, room.name)
    val enterLabel = stringResource(R.string.village_house_enter_label_fmt, room.name)
    Box(
        Modifier
            .at(house.slot.centerX - VillageLayout.CELL_WIDTH_DP / 2, house.slot.top)
            .size(VillageLayout.CELL_WIDTH_DP.dp, VillageLayout.CELL_HEIGHT_DP.dp),
    ) {
        Image(
            painter = painterResource(villageHouseDrawable(house.room.roomId)),
            contentDescription = houseContentDesc,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(VillageLayout.HOUSE_SIZE_DP.dp)
                // 투명 PNG 위에 네모 물결 효과가 번지지 않게 표시 효과는 끈다.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = enterLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
                .testTag("villageHouse-${room.roomId}"),
            contentScale = ContentScale.Fit,
        )
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (VillageLayout.HOUSE_SIZE_DP - VillageLayout.FACES_OVERLAP_DP).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            MapRoomFaces(room.roomId, room.memberCount, faces, personFaces, Modifier.clickable(onClick = onClick))
            MapRoomLabel(room.name, room.memberCount, onClick)
        }
    }
}
