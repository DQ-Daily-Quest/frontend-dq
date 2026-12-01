package com.dailyquest.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dailyquest.app.data.decor.DecorItem
import com.dailyquest.app.data.decor.FrontLayout
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontPlacement
import com.dailyquest.app.data.decor.FrontRoom
import com.dailyquest.app.data.decor.FrontRoomCatalog
import com.dailyquest.app.data.decor.FrontRoomCatalogs
import com.dailyquest.app.data.decor.Rotation
import com.dailyquest.app.ui.decor.Room3dController
import com.dailyquest.app.ui.decor.Room3dView
import com.dailyquest.app.ui.decor.RoomThumbnail
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.dailyquest.app.ui.theme.DQColors
import com.dailyquest.app.ui.theme.DailyQuestTheme

/**
 * 3D 방 3단계 디버그 전용 확인 화면. debug 빌드에만 들어가고 런처 아이콘이 없다.
 * `adb shell am start -n com.dailyquest.app/.debug.Room3dTestActivity`
 * 서버 없이 예시 배치(모서리·2칸·2×2·방향·러그 겹침)를 3D 방에 놓아 위치와 방향을 눈으로 확인한다.
 * 아래 크게 보기 방은 가구를 눌러 고르고(4-1) 끌어 옮기고(4-2) ↺·↻로 90도씩 돌린다(4-3). 겹친 가구는 빨갛게 보인다.
 * 고른 가구 이름·칸·방향과 겹친 가구 수가 아래에 나온다.
 * "사진 찍기"(4-4): 저장할 때와 같은 방법으로 방 사진(640×480 JPG)을 만들어 아래에 보여 주고 앱 캐시 `room_thumb.jpg`에 쓴다(서버에 올리지 않음).
 *
 * 방 그림 찍기(`--es capture black|white`): 빈 방 3D만 화면 가로(1080px)에 꽉 차게 검은/흰 배경으로 그린다.
 * 두 장을 찍어 배경을 빼면 투명 배경 방 그림이 된다(3D가 그려지기 전에 까는 `room_10x8_3d.png`).
 */
class Room3dTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val capture = intent.getStringExtra("capture")
        setContent {
            DailyQuestTheme {
                if (capture != null) RoomPictureCapture(if (capture == "white") Color.White else Color.Black)
                else Room3dTestScreen()
            }
        }
    }
}

/** 예시 배치: (가구 code, 시작 칸 x, y, 방향). gridX = 0이 화면 오른쪽, gridY = 0이 뒷벽. */
private val LAYOUTS: List<Pair<String, List<Triple<String, Pair<Int, Int>, Rotation>>>> = listOf(
    "모서리" to listOf(
        Triple("desk_oak", 0 to 0, Rotation.R0),           // 뒤·오른쪽 구석 (3×2)
        Triple("bookshelf_oak", 8 to 0, Rotation.R0),      // 뒤·왼쪽 구석 (2×1)
        Triple("bed_lilac", 7 to 5, Rotation.R0),          // 앞·왼쪽 구석 (3×3)
        Triple("plant_green", 0 to 7, Rotation.R0),        // 앞·오른쪽 구석
        Triple("rug_sage", 3 to 3, Rotation.R0),           // 가운데 러그 (3×3)
        Triple("chair_sage", 4 to 4, Rotation.R0),         // 러그 위 의자
    ),
    "방향" to listOf(
        // 소파 3×2: 90°·270°면 2×3
        Triple("sofa_oat", 0 to 1, Rotation.R0),
        Triple("sofa_oat", 3 to 1, Rotation.R90),
        Triple("sofa_oat", 5 to 1, Rotation.R180),
        Triple("sofa_oat", 8 to 1, Rotation.R270),
        Triple("chair_sage", 1 to 5, Rotation.R0),
        Triple("chair_sage", 3 to 5, Rotation.R90),
        Triple("chair_sage", 5 to 5, Rotation.R180),
        Triple("chair_sage", 7 to 5, Rotation.R270),
    ),
    "앞줄 10개" to (0 until 10).map { Triple("chair_sage", it to 7, Rotation.R0) },
    "빈 방" to emptyList(),
)

private fun build(catalog: FrontRoomCatalog, layout: List<Triple<String, Pair<Int, Int>, Rotation>>): List<FrontPlacedFurniture> =
    layout.mapIndexed { i, (code, xy, rot) ->
        val spec = catalog.furniture(code)!!
        FrontPlacedFurniture(DecorItem(1000L + i, code, "DECO", code, null), FrontPlacement(spec, xy.first, xy.second, rot))
    }

@Composable
private fun Room3dTestScreen() {
    val context = LocalContext.current
    val catalog = remember { FrontRoomCatalogs.load(context) }
    var which by remember { mutableIntStateOf(0) }
    var furniture by remember(which) { mutableStateOf(build(catalog, LAYOUTS[which].second)) }
    var selected by remember(which) { mutableStateOf<Int?>(null) }
    val problems = remember(furniture) { FrontLayout.problems(catalog, furniture.map { it.placement }) }
    val controller = remember { Room3dController() }
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var photoInfo by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(DQColors.Bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("3D 방 확인 (debug)", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LAYOUTS.forEachIndexed { i, (name, _) ->
                FilterChip(selected = which == i, onClick = { which = i }, label = { Text(name) }, modifier = Modifier.testTag("layout_$i"))
            }
        }
        Room3dView(FrontRoom.CODE, furniture, Modifier.fillMaxWidth().aspectRatio(358f / 252f).background(DQColors.Soft))
        Text("크게 보기(눌러서 고르기, 두 손가락 확대·이동, 두 번 탭 되돌리기)", style = MaterialTheme.typography.bodySmall)
        Room3dView(
            FrontRoom.CODE, furniture, Modifier.fillMaxWidth().aspectRatio(1080f / 760f).background(DQColors.Soft), zoomable = true,
            selectedIndex = selected, onSelect = { selected = it }, problemIndices = problems, controller = controller,
            onMove = { i, x, y ->
                furniture = furniture.mapIndexed { j, f -> if (j == i) f.copy(placement = f.placement.copy(gridX = x, gridY = y)) else f }
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                selected?.let { furniture[it].let { f -> "${it + 1}번 ${f.item.code} (${f.placement.gridX}, ${f.placement.gridY}) ${f.placement.rotation.degrees}°" } } ?: "고른 가구 없음",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).testTag("pickedName"),
            )
            for ((label, clockwise) in listOf("↺" to false, "↻" to true)) {
                OutlinedButton(
                    onClick = {
                        val i = selected ?: return@OutlinedButton
                        furniture = furniture.mapIndexed { j, f -> if (j == i) f.copy(placement = FrontLayout.rotate(catalog, f.placement, clockwise)) else f }
                    },
                    enabled = selected != null, modifier = Modifier.testTag(if (clockwise) "rotateRight" else "rotateLeft"),
                ) { Text(label) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("겹친 가구 ${problems.size}개", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).testTag("problemCount"))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val started = System.currentTimeMillis()
                        val shot = controller.capture()
                        val jpeg = shot?.let { withContext(Dispatchers.Default) { RoomThumbnail.fromRoomView(it, DQColors.Soft.toArgb()) } }
                        photoInfo = if (jpeg == null) "사진 실패" else "사진 ${jpeg.size / 1024}KB, ${System.currentTimeMillis() - started}ms"
                        photo = jpeg?.let {
                            File(context.cacheDir, "room_thumb.jpg").writeBytes(it)
                            BitmapFactory.decodeByteArray(it, 0, it.size).asImageBitmap()
                        }
                    }
                },
                modifier = Modifier.testTag("capture"),
            ) { Text("사진 찍기") }
        }
        if (photoInfo.isNotEmpty()) Text(photoInfo, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("photoInfo"))
        photo?.let { Image(it, null, Modifier.fillMaxWidth(0.6f).aspectRatio(4f / 3f)) }
    }
}

/** 방 그림 찍기: 빈 방 3D만, 가로 꽉 차게 방 그림 비율(1080×617)로. 방 그림은 깔지 않는다. */
@Composable
private fun RoomPictureCapture(background: Color) {
    Column(Modifier.fillMaxSize().background(background).systemBarsPadding()) {
        Room3dView(
            FrontRoom.CODE, emptyList(),
            Modifier.fillMaxWidth().aspectRatio(1080f / 617f).background(background).testTag("roomCapture"),
            showPicture = false,
        )
    }
}
